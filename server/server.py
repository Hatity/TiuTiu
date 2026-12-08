#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Natity Chat —— 轻量级即时通讯服务端
单文件 · 纯标准库 · SQLite 存储

接口总览
  POST /api/auth/register        注册
  POST /api/auth/login           登录
  POST /api/auth/logout          退出
  GET  /api/me                   我的资料
  POST /api/me                   修改昵称/头像
  GET  /api/users/search?q=      搜索用户
  GET  /api/friends              好友列表
  POST /api/friends/request      发起好友申请
  GET  /api/friends/requests     收到的申请
  POST /api/friends/respond      同意/拒绝
  DELETE /api/friends/{id}       删除好友
  GET  /api/chats                会话列表
  POST /api/chats/private        创建/获取单聊
  POST /api/chats/group          创建群聊
  POST /api/chats/{id}/members   拉人进群
  GET  /api/chats/{id}           会话详情（含成员）
  GET  /api/chats/{id}/messages  拉消息（after_id / before_id / limit）
  POST /api/chats/{id}/messages  发消息
  POST /api/upload?name=&mime=   上传文件（原始字节）
  GET  /api/files/{id}           下载文件
  GET  /api/updates?cursor=      增量拉取（轮询）
  GET  /api/health               健康检查
"""

import json
import os
import re
import sqlite3
import hashlib
import secrets
import time
import threading
import mimetypes
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import urlparse, parse_qs, unquote

BASE = os.path.dirname(os.path.abspath(__file__))
DB_PATH = os.path.join(BASE, "chat.db")
FILE_DIR = os.path.join(BASE, "files")
HOST = os.environ.get("CHAT_HOST", "127.0.0.1")
PORT = int(os.environ.get("CHAT_PORT", "8000"))

MAX_BODY = 32 * 1024 * 1024          # 单次请求上限 32 MB
RATE_WINDOW = 60                     # 秒
RATE_LIMIT_LOGIN = 15                # 登录：每 IP 每分钟
RATE_LIMIT_REGISTER = 20             # 注册：每 IP 每分钟
MAX_TEXT = 4000                      # 文本消息上限
TOKEN_TTL = 60 * 60 * 24 * 90        # 90 天

MSG_TYPES = {"text", "image", "sticker", "file", "system"}

_rl_lock = threading.Lock()
_rl_bucket = {}          # ip -> [window_start, count]

os.makedirs(FILE_DIR, exist_ok=True)


# --------------------------------------------------------------------------
#  数据库
# --------------------------------------------------------------------------
def conn():
    c = sqlite3.connect(DB_PATH, timeout=15)
    c.row_factory = sqlite3.Row
    c.execute("PRAGMA journal_mode=WAL")
    c.execute("PRAGMA foreign_keys=ON")
    return c


SCHEMA = """
CREATE TABLE IF NOT EXISTS users(
  id          INTEGER PRIMARY KEY AUTOINCREMENT,
  username    TEXT UNIQUE NOT NULL,
  nickname    TEXT NOT NULL,
  avatar      TEXT DEFAULT '',
  salt        TEXT NOT NULL,
  pwd         TEXT NOT NULL,
  created_at  INTEGER NOT NULL,
  last_seen   INTEGER DEFAULT 0
);

CREATE TABLE IF NOT EXISTS tokens(
  token       TEXT PRIMARY KEY,
  user_id     INTEGER NOT NULL,
  created_at  INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS friend_requests(
  id          INTEGER PRIMARY KEY AUTOINCREMENT,
  from_id     INTEGER NOT NULL,
  to_id       INTEGER NOT NULL,
  note        TEXT DEFAULT '',
  status      TEXT DEFAULT 'pending',   -- pending / accepted / rejected
  created_at  INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_fr_to ON friend_requests(to_id, status);

CREATE TABLE IF NOT EXISTS friends(
  user_id     INTEGER NOT NULL,
  friend_id   INTEGER NOT NULL,
  created_at  INTEGER NOT NULL,
  PRIMARY KEY(user_id, friend_id)
);

CREATE TABLE IF NOT EXISTS chats(
  id          INTEGER PRIMARY KEY AUTOINCREMENT,
  type        TEXT NOT NULL,            -- private / group
  title       TEXT DEFAULT '',
  owner_id    INTEGER NOT NULL,
  created_at  INTEGER NOT NULL,
  updated_at  INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS chat_members(
  chat_id     INTEGER NOT NULL,
  user_id     INTEGER NOT NULL,
  joined_at   INTEGER NOT NULL,
  PRIMARY KEY(chat_id, user_id)
);
CREATE INDEX IF NOT EXISTS idx_cm_user ON chat_members(user_id);

CREATE TABLE IF NOT EXISTS messages(
  id          INTEGER PRIMARY KEY AUTOINCREMENT,
  chat_id     INTEGER NOT NULL,
  sender_id   INTEGER NOT NULL,
  type        TEXT NOT NULL,
  content     TEXT DEFAULT '',
  file_id     TEXT DEFAULT '',
  created_at  INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_msg_chat ON messages(chat_id, id);

CREATE TABLE IF NOT EXISTS files(
  id          TEXT PRIMARY KEY,
  name        TEXT NOT NULL,
  mime        TEXT NOT NULL,
  size        INTEGER NOT NULL,
  path        TEXT NOT NULL,
  uploader_id INTEGER NOT NULL,
  created_at  INTEGER NOT NULL
);
"""


def init_db():
    c = conn()
    c.executescript(SCHEMA)
    c.commit()
    c.close()


# --------------------------------------------------------------------------
#  工具
# --------------------------------------------------------------------------
def hash_pwd(pwd: str, salt: str) -> str:
    return hashlib.pbkdf2_hmac("sha256", pwd.encode(), bytes.fromhex(salt), 120000).hex()


def now() -> int:
    return int(time.time())


def safe_filename(name: str) -> str:
    name = unquote(name or "file")
    name = name.replace("\\", "_").replace("/", "_").strip()
    name = re.sub(r"[\x00-\x1f]", "", name)
    return name[:120] or "file"


def row_user(r) -> dict:
    return {
        "id": r["id"],
        "username": r["username"],
        "nickname": r["nickname"],
        "avatar": r["avatar"] or "",
    }


def row_msg(r) -> dict:
    return {
        "id": r["id"],
        "chat_id": r["chat_id"],
        "sender_id": r["sender_id"],
        "type": r["type"],
        "content": r["content"],
        "file_id": r["file_id"] or "",
        "created_at": r["created_at"],
    }


# --------------------------------------------------------------------------
#  业务
# --------------------------------------------------------------------------
class Api:
    def __init__(self, h):
        self.h = h
        self.c = conn()

    # ---------- 认证 ----------
    def register(self, d):
        u = (d.get("username") or "").strip()
        p = d.get("password") or ""
        nick = (d.get("nickname") or u).strip()[:24]
        if not re.fullmatch(r"[A-Za-z0-9_]{3,32}", u):
            return 400, "BAD_USERNAME", "用户名只能是 3-32 位字母数字下划线"
        if len(p) < 6:
            return 400, "BAD_PASSWORD", "密码至少 6 位"
        salt = secrets.token_hex(16)
        try:
            self.c.execute(
                "INSERT INTO users(username,nickname,salt,pwd,created_at) VALUES(?,?,?,?,?)",
                (u, nick, salt, hash_pwd(p, salt), now()),
            )
            self.c.commit()
        except sqlite3.IntegrityError:
            return 400, "USERNAME_TAKEN", "用户名已被占用"
        uid = self.c.execute("SELECT id FROM users WHERE username=?", (u,)).fetchone()["id"]
        return 200, "OK", {"token": self._token(uid), "user": self._user(uid)}

    def login(self, d):
        u = (d.get("username") or "").strip()
        p = d.get("password") or ""
        r = self.c.execute("SELECT * FROM users WHERE username=?", (u,)).fetchone()
        if not r or hash_pwd(p, r["salt"]) != r["pwd"]:
            return 401, "BAD_CREDENTIALS", "用户名或密码错误"
        self.c.execute("UPDATE users SET last_seen=? WHERE id=?", (now(), r["id"]))
        self.c.commit()
        return 200, "OK", {"token": self._token(r["id"]), "user": self._user(r["id"])}

    def _token(self, uid):
        t = secrets.token_hex(32)
        self.c.execute("INSERT INTO tokens(token,user_id,created_at) VALUES(?,?,?)",
                       (t, uid, now()))
        self.c.commit()
        return t

    def _user(self, uid):
        r = self.c.execute("SELECT * FROM users WHERE id=?", (uid,)).fetchone()
        return row_user(r) if r else None

    # ---------- 资料 ----------
    def me(self, uid):
        u = self._user(uid)
        n_friends = self.c.execute("SELECT COUNT(*) c FROM friends WHERE user_id=?", (uid,)).fetchone()["c"]
        n_chats = self.c.execute("SELECT COUNT(*) c FROM chat_members WHERE user_id=?", (uid,)).fetchone()["c"]
        u["friends"] = n_friends
        u["chats"] = n_chats
        return 200, "OK", u

    def update_me(self, uid, d):
        nick = d.get("nickname")
        avatar = d.get("avatar")
        if nick is not None:
            nick = nick.strip()[:24]
            if not nick:
                return 400, "BAD_NICKNAME", "昵称不能为空"
            self.c.execute("UPDATE users SET nickname=? WHERE id=?", (nick, uid))
        if avatar is not None:
            self.c.execute("UPDATE users SET avatar=? WHERE id=?", (avatar, uid))
        self.c.commit()
        return 200, "OK", self._user(uid)

    def search(self, uid, q):
        q = (q or "").strip()
        if not q:
            return 200, "OK", []
        like = f"%{q}%"
        rows = self.c.execute(
            "SELECT * FROM users WHERE id<>? AND (username LIKE ? OR nickname LIKE ?) LIMIT 30",
            (uid, like, like)).fetchall()
        friends = {r["friend_id"] for r in
                   self.c.execute("SELECT friend_id FROM friends WHERE user_id=?", (uid,))}
        out = []
        for r in rows:
            u = row_user(r)
            u["is_friend"] = r["id"] in friends
            out.append(u)
        return 200, "OK", out

    # ---------- 好友 ----------
    def friends(self, uid):
        rows = self.c.execute("""
            SELECT u.* FROM friends f JOIN users u ON u.id=f.friend_id
            WHERE f.user_id=? ORDER BY u.nickname
        """, (uid,)).fetchall()
        return 200, "OK", [row_user(r) for r in rows]

    def friend_request(self, uid, d):
        target = int(d.get("user_id") or 0)
        if target == uid:
            return 400, "SELF", "不能加自己"
        if not self.c.execute("SELECT 1 FROM users WHERE id=?", (target,)).fetchone():
            return 404, "USER_NOT_FOUND", "用户不存在"
        if self.c.execute("SELECT 1 FROM friends WHERE user_id=? AND friend_id=?",
                          (uid, target)).fetchone():
            return 400, "ALREADY_FRIEND", "已经是好友"
        # 对方已经申请过我 → 直接互加
        rev = self.c.execute(
            "SELECT * FROM friend_requests WHERE from_id=? AND to_id=? AND status='pending'",
            (target, uid)).fetchone()
        if rev:
            self._be_friends(uid, target)
            self.c.execute("UPDATE friend_requests SET status='accepted' WHERE id=?", (rev["id"],))
            self.c.commit()
            return 200, "OK", {"auto_accepted": True}
        if self.c.execute(
                "SELECT 1 FROM friend_requests WHERE from_id=? AND to_id=? AND status='pending'",
                (uid, target)).fetchone():
            return 400, "DUPLICATE", "已经申请过了"
        self.c.execute(
            "INSERT INTO friend_requests(from_id,to_id,note,created_at) VALUES(?,?,?,?)",
            (uid, target, (d.get("note") or "")[:60], now()))
        self.c.commit()
        return 200, "OK", {"auto_accepted": False}

    def friend_requests(self, uid):
        rows = self.c.execute("""
            SELECT r.*, u.username, u.nickname, u.avatar
            FROM friend_requests r JOIN users u ON u.id=r.from_id
            WHERE r.to_id=? AND r.status='pending' ORDER BY r.id DESC
        """, (uid,)).fetchall()
        return 200, "OK", [{
            "id": r["id"], "from": {"id": r["from_id"], "username": r["username"],
                                    "nickname": r["nickname"], "avatar": r["avatar"] or ""},
            "note": r["note"], "created_at": r["created_at"],
        } for r in rows]

    def friend_respond(self, uid, d):
        rid = int(d.get("request_id") or 0)
        accept = bool(d.get("accept"))
        r = self.c.execute("SELECT * FROM friend_requests WHERE id=? AND to_id=? AND status='pending'",
                           (rid, uid)).fetchone()
        if not r:
            return 404, "NOT_FOUND", "申请不存在"
        if accept:
            self._be_friends(r["from_id"], uid)
            self.c.execute("UPDATE friend_requests SET status='accepted' WHERE id=?", (rid,))
        else:
            self.c.execute("UPDATE friend_requests SET status='rejected' WHERE id=?", (rid,))
        self.c.commit()
        return 200, "OK", {"accepted": accept}

    def friend_delete(self, uid, fid):
        self.c.execute("DELETE FROM friends WHERE (user_id=? AND friend_id=?) OR (user_id=? AND friend_id=?)",
                       (uid, fid, fid, uid))
        self.c.commit()
        return 200, "OK", {}

    def _be_friends(self, a, b):
        t = now()
        self.c.execute("INSERT OR IGNORE INTO friends(user_id,friend_id,created_at) VALUES(?,?,?)", (a, b, t))
        self.c.execute("INSERT OR IGNORE INTO friends(user_id,friend_id,created_at) VALUES(?,?,?)", (b, a, t))
        self.c.commit()

    # ---------- 会话 ----------
    def chats(self, uid):
        rows = self.c.execute("""
            SELECT c.* FROM chats c JOIN chat_members m ON m.chat_id=c.id
            WHERE m.user_id=? ORDER BY c.updated_at DESC
        """, (uid,)).fetchall()
        out = []
        for c in rows:
            out.append(self._chat_view(c, uid))
        return 200, "OK", out

    def _chat_view(self, c, uid):
        cid = c["id"]
        last = self.c.execute(
            "SELECT * FROM messages WHERE chat_id=? ORDER BY id DESC LIMIT 1", (cid,)).fetchone()
        members = self.c.execute("""
            SELECT u.* FROM chat_members m JOIN users u ON u.id=m.user_id WHERE m.chat_id=?
        """, (cid,)).fetchall()
        title = c["title"]
        if c["type"] == "private":
            other = next((m for m in members if m["id"] != uid), None)
            title = other["nickname"] if other else "私聊"
        return {
            "id": cid,
            "type": c["type"],
            "title": title,
            "owner_id": c["owner_id"],
            "updated_at": c["updated_at"],
            "members": [row_user(m) for m in members],
            "last": row_msg(last) if last else None,
        }

    def private_chat(self, uid, d):
        other = int(d.get("user_id") or 0)
        if other == uid:
            return 400, "SELF", "不能和自己聊天"
        if not self.c.execute("SELECT 1 FROM users WHERE id=?", (other,)).fetchone():
            return 404, "USER_NOT_FOUND", "用户不存在"
        # 已有单聊则复用
        r = self.c.execute("""
            SELECT c.* FROM chats c
            JOIN chat_members a ON a.chat_id=c.id AND a.user_id=?
            JOIN chat_members b ON b.chat_id=c.id AND b.user_id=?
            WHERE c.type='private' LIMIT 1
        """, (uid, other)).fetchone()
        if r:
            return 200, "OK", self._chat_view(r, uid)
        t = now()
        cur = self.c.execute(
            "INSERT INTO chats(type,title,owner_id,created_at,updated_at) VALUES('private','',?,?,?)",
            (uid, t, t))
        cid = cur.lastrowid
        self.c.executemany("INSERT INTO chat_members(chat_id,user_id,joined_at) VALUES(?,?,?)",
                           [(cid, uid, t), (cid, other, t)])
        self.c.commit()
        c = self.c.execute("SELECT * FROM chats WHERE id=?", (cid,)).fetchone()
        return 200, "OK", self._chat_view(c, uid)

    def group_chat(self, uid, d):
        title = (d.get("title") or "").strip()[:32]
        if not title:
            return 400, "BAD_TITLE", "群名不能为空"
        ids = {int(x) for x in (d.get("member_ids") or []) if str(x).isdigit()}
        ids.discard(uid)
        t = now()
        cur = self.c.execute(
            "INSERT INTO chats(type,title,owner_id,created_at,updated_at) VALUES('group',?,?,?,?)",
            (title, uid, t, t))
        cid = cur.lastrowid
        rows = [(cid, uid, t)] + [(cid, m, t) for m in ids]
        self.c.executemany("INSERT OR IGNORE INTO chat_members(chat_id,user_id,joined_at) VALUES(?,?,?)", rows)
        self.c.execute(
            "INSERT INTO messages(chat_id,sender_id,type,content,created_at) VALUES(?,?,'system',?,?)",
            (cid, uid, f"{self._user(uid)['nickname']} 创建了群聊", t))
        self.c.commit()
        c = self.c.execute("SELECT * FROM chats WHERE id=?", (cid,)).fetchone()
        return 200, "OK", self._chat_view(c, uid)

    def add_members(self, uid, cid, d):
        if not self._is_member(cid, uid):
            return 403, "NOT_MEMBER", "不在该会话中"
        ids = [int(x) for x in (d.get("user_ids") or []) if str(x).isdigit()]
        t = now()
        self.c.executemany("INSERT OR IGNORE INTO chat_members(chat_id,user_id,joined_at) VALUES(?,?,?)",
                           [(cid, m, t) for m in ids])
        self.c.execute("UPDATE chats SET updated_at=? WHERE id=?", (t, cid))
        self.c.commit()
        c = self.c.execute("SELECT * FROM chats WHERE id=?", (cid,)).fetchone()
        return 200, "OK", self._chat_view(c, uid)

    def chat_detail(self, uid, cid):
        if not self._is_member(cid, uid):
            return 403, "NOT_MEMBER", "不在该会话中"
        c = self.c.execute("SELECT * FROM chats WHERE id=?", (cid,)).fetchone()
        if not c:
            return 404, "NOT_FOUND", "会话不存在"
        return 200, "OK", self._chat_view(c, uid)

    def _is_member(self, cid, uid):
        return bool(self.c.execute("SELECT 1 FROM chat_members WHERE chat_id=? AND user_id=?",
                                   (cid, uid)).fetchone())

    # ---------- 消息 ----------
    def messages(self, uid, cid, q):
        if not self._is_member(cid, uid):
            return 403, "NOT_MEMBER", "不在该会话中"
        after = q.get("after_id", [None])[0]
        before = q.get("before_id", [None])[0]
        limit = min(int(q.get("limit", ["50"])[0] or 50), 200)
        if after:
            rows = self.c.execute(
                "SELECT * FROM messages WHERE chat_id=? AND id>? ORDER BY id ASC LIMIT ?",
                (cid, int(after), limit)).fetchall()
        elif before:
            rows = self.c.execute(
                "SELECT * FROM messages WHERE chat_id=? AND id<? ORDER BY id DESC LIMIT ?",
                (cid, int(before), limit)).fetchall()
            rows = list(reversed(rows))
        else:
            rows = self.c.execute(
                "SELECT * FROM messages WHERE chat_id=? ORDER BY id DESC LIMIT ?",
                (cid, limit)).fetchall()
            rows = list(reversed(rows))
        return 200, "OK", [row_msg(r) for r in rows]

    def send(self, uid, cid, d):
        if not self._is_member(cid, uid):
            return 403, "NOT_MEMBER", "不在该会话中"
        mtype = (d.get("type") or "text").strip()
        if mtype not in MSG_TYPES:
            return 400, "BAD_TYPE", "不支持的消息类型"
        content = (d.get("content") or "")[:MAX_TEXT]
        file_id = (d.get("file_id") or "").strip()
        if mtype == "text" and not content.strip():
            return 400, "EMPTY", "消息不能为空"
        if mtype in ("image", "sticker", "file") and not file_id:
            return 400, "NO_FILE", "缺少文件"
        if file_id and not self.c.execute("SELECT 1 FROM files WHERE id=?", (file_id,)).fetchone():
            return 404, "FILE_NOT_FOUND", "文件不存在"
        t = now()
        cur = self.c.execute(
            "INSERT INTO messages(chat_id,sender_id,type,content,file_id,created_at) VALUES(?,?,?,?,?,?)",
            (cid, uid, mtype, content, file_id, t))
        self.c.execute("UPDATE chats SET updated_at=? WHERE id=?", (t, cid))
        self.c.commit()
        r = self.c.execute("SELECT * FROM messages WHERE id=?", (cur.lastrowid,)).fetchone()
        return 200, "OK", row_msg(r)

    def updates(self, uid, q):
        cursor = int(q.get("cursor", ["0"])[0] or 0)
        rows = self.c.execute("""
            SELECT m.* FROM messages m
            JOIN chat_members cm ON cm.chat_id=m.chat_id AND cm.user_id=?
            WHERE m.id > ? ORDER BY m.id ASC LIMIT 200
        """, (uid, cursor)).fetchall()
        reqs = self.c.execute(
            "SELECT COUNT(*) c FROM friend_requests WHERE to_id=? AND status='pending'",
            (uid,)).fetchone()["c"]
        return 200, "OK", {
            "messages": [row_msg(r) for r in rows],
            "cursor": rows[-1]["id"] if rows else cursor,
            "pending_requests": reqs,
        }

    # ---------- 文件 ----------
    def upload(self, uid, q, raw):
        name = safe_filename(q.get("name", ["file"])[0])
        mime = q.get("mime", ["application/octet-stream"])[0] or "application/octet-stream"
        if not raw:
            return 400, "EMPTY_FILE", "空文件"
        if len(raw) > MAX_BODY:
            return 413, "TOO_LARGE", "文件过大"
        fid = secrets.token_hex(12)
        path = os.path.join(FILE_DIR, fid)
        with open(path, "wb") as f:
            f.write(raw)
        self.c.execute(
            "INSERT INTO files(id,name,mime,size,path,uploader_id,created_at) VALUES(?,?,?,?,?,?,?)",
            (fid, name, mime, len(raw), path, uid, now()))
        self.c.commit()
        return 200, "OK", {"id": fid, "name": name, "mime": mime, "size": len(raw),
                           "url": f"/api/files/{fid}"}


# --------------------------------------------------------------------------
#  HTTP
# --------------------------------------------------------------------------
class Handler(BaseHTTPRequestHandler):
    server_version = "NatityChat/2.0"
    protocol_version = "HTTP/1.1"

    def log_message(self, fmt, *args):
        pass

    # ---- 基础 ----
    def _is_head(self):
        return self.command == "HEAD"

    def _json(self, code, obj):
        b = json.dumps(obj, ensure_ascii=False).encode()
        self.send_response(code)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(b)))
        self.send_header("Access-Control-Allow-Origin", "*")
        self.end_headers()
        if not self._is_head():
            self.wfile.write(b)

    def ok(self, data): self._json(200, {"ok": True, "data": data})
    def err(self, code, e, m=""): self._json(code, {"ok": False, "error": e, "message": m})

    def _body_json(self):
        n = int(self.headers.get("Content-Length") or 0)
        if n <= 0:
            return {}
        if n > MAX_BODY:
            return None
        try:
            return json.loads(self.rfile.read(n).decode("utf-8"))
        except Exception:
            return None

    def _raw_body(self):
        n = int(self.headers.get("Content-Length") or 0)
        if n <= 0:
            return b""
        if n > MAX_BODY:
            return None
        return self.rfile.read(n)

    def _rate_ok(self, limit):
        ip = (self.headers.get("X-Real-IP") or self.client_address[0] or "").strip()
        now_ts = now()
        with _rl_lock:
            # 顺手清理过期记录，避免内存一直涨
            if len(_rl_bucket) > 2000:
                for k in [k for k, v in _rl_bucket.items()
                          if now_ts - v[0] >= RATE_WINDOW * 2]:
                    _rl_bucket.pop(k, None)
            rec = _rl_bucket.get(ip)
            if rec is None or now_ts - rec[0] >= RATE_WINDOW:
                _rl_bucket[ip] = [now_ts, 1]
                return True
            rec[1] += 1
            return rec[1] <= limit

    def _auth(self):
        h = self.headers.get("Authorization", "")
        if not h.startswith("Bearer "):
            return None
        t = h[7:].strip()
        c = conn()
        r = c.execute("SELECT user_id, created_at FROM tokens WHERE token=?", (t,)).fetchone()
        c.close()
        if not r:
            return None
        if now() - r["created_at"] > TOKEN_TTL:
            return None
        return r["user_id"]

    def do_OPTIONS(self):
        self.send_response(204)
        self.send_header("Access-Control-Allow-Origin", "*")
        self.send_header("Access-Control-Allow-Methods", "GET,POST,DELETE,OPTIONS")
        self.send_header("Access-Control-Allow-Headers", "Authorization,Content-Type")
        self.send_header("Content-Length", "0")
        self.end_headers()

    # ---- HEAD ----
    def do_HEAD(self):
        self.do_GET()

    # ---- GET ----
    def do_GET(self):
        u = urlparse(self.path)
        p = u.path
        q = parse_qs(u.query)

        if p == "/api/health":
            return self.ok({"status": "up", "time": now()})

        if p.startswith("/api/files/"):
            return self.serve_file(p.split("/")[-1])

        uid = self._auth()
        if not uid:
            return self.err(401, "UNAUTHORIZED", "请先登录")

        api = Api(self)
        try:
            if p == "/api/me":
                return self._ret(api.me(uid))
            if p == "/api/users/search":
                return self._ret(api.search(uid, q.get("q", [""])[0]))
            if p == "/api/friends":
                return self._ret(api.friends(uid))
            if p == "/api/friends/requests":
                return self._ret(api.friend_requests(uid))
            if p == "/api/chats":
                return self._ret(api.chats(uid))
            if p == "/api/updates":
                return self._ret(api.updates(uid, q))
            m = re.fullmatch(r"/api/chats/(\d+)/messages", p)
            if m:
                return self._ret(api.messages(uid, int(m.group(1)), q))
            m = re.fullmatch(r"/api/chats/(\d+)", p)
            if m:
                return self._ret(api.chat_detail(uid, int(m.group(1))))
            return self.err(404, "NOT_FOUND", "接口不存在")
        finally:
            api.c.close()

    # ---- POST ----
    def do_POST(self):
        u = urlparse(self.path)
        p = u.path
        q = parse_qs(u.query)

        if p == "/api/auth/register" or p == "/api/auth/login":
            limit = RATE_LIMIT_REGISTER if p.endswith("register") else RATE_LIMIT_LOGIN
            if not self._rate_ok(limit):
                return self.err(429, "TOO_MANY", "操作太频繁，请稍后再试")
            d = self._body_json()
            if d is None:
                return self.err(400, "BAD_JSON", "请求体不是合法 JSON")
            api = Api(self)
            try:
                if p.endswith("register"):
                    return self._ret(api.register(d))
                return self._ret(api.login(d))
            finally:
                api.c.close()

        uid = self._auth()
        if not uid:
            return self.err(401, "UNAUTHORIZED", "请先登录")

        if p == "/api/upload":
            raw = self._raw_body()
            if raw is None:
                return self.err(413, "TOO_LARGE", "文件过大")
            api = Api(self)
            try:
                return self._ret(api.upload(uid, q, raw))
            finally:
                api.c.close()

        d = self._body_json()
        if d is None:
            return self.err(400, "BAD_JSON", "请求体不是合法 JSON")
        api = Api(self)
        try:
            if p == "/api/auth/logout":
                h = self.headers.get("Authorization", "")
                if h.startswith("Bearer "):
                    api.c.execute("DELETE FROM tokens WHERE token=?", (h[7:].strip(),))
                    api.c.commit()
                return self.ok({})
            if p == "/api/me":
                return self._ret(api.update_me(uid, d))
            if p == "/api/friends/request":
                return self._ret(api.friend_request(uid, d))
            if p == "/api/friends/respond":
                return self._ret(api.friend_respond(uid, d))
            if p == "/api/chats/private":
                return self._ret(api.private_chat(uid, d))
            if p == "/api/chats/group":
                return self._ret(api.group_chat(uid, d))
            m = re.fullmatch(r"/api/chats/(\d+)/messages", p)
            if m:
                return self._ret(api.send(uid, int(m.group(1)), d))
            m = re.fullmatch(r"/api/chats/(\d+)/members", p)
            if m:
                return self._ret(api.add_members(uid, int(m.group(1)), d))
            return self.err(404, "NOT_FOUND", "接口不存在")
        finally:
            api.c.close()

    # ---- DELETE ----
    def do_DELETE(self):
        u = urlparse(self.path)
        p = u.path
        uid = self._auth()
        if not uid:
            return self.err(401, "UNAUTHORIZED", "请先登录")
        m = re.fullmatch(r"/api/friends/(\d+)", p)
        if m:
            api = Api(self)
            try:
                return self._ret(api.friend_delete(uid, int(m.group(1))))
            finally:
                api.c.close()
        return self.err(404, "NOT_FOUND", "接口不存在")

    # ---- 内部 ----
    def _ret(self, triple):
        code, errcode, payload = triple
        if code == 200:
            return self.ok(payload)
        return self.err(code, errcode, payload if isinstance(payload, str) else "")

    def serve_file(self, fid):
        c = conn()
        r = c.execute("SELECT * FROM files WHERE id=?", (fid,)).fetchone()
        c.close()
        if not r or not os.path.exists(r["path"]):
            return self.err(404, "NOT_FOUND", "文件不存在")
        size = os.path.getsize(r["path"])
        self.send_response(200)
        self.send_header("Content-Type", r["mime"])
        self.send_header("Content-Length", str(size))
        self.send_header("Content-Disposition",
                         f'inline; filename*=UTF-8\'\'{r["name"]}')
        self.send_header("Access-Control-Allow-Origin", "*")
        self.send_header("Cache-Control", "public, max-age=86400")
        self.end_headers()
        if self._is_head():
            return
        with open(r["path"], "rb") as f:
            while True:
                chunk = f.read(64 * 1024)
                if not chunk:
                    break
                self.wfile.write(chunk)


class Server(ThreadingHTTPServer):
    daemon_threads = True
    allow_reuse_address = True


def main():
    init_db()
    srv = Server((HOST, PORT), Handler)
    print(f"natity chat listening on {HOST}:{PORT}", flush=True)
    srv.serve_forever()


if __name__ == "__main__":
    main()
