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
import hmac
import secrets
import time
import threading
import mimetypes
import random
import smtplib
import ssl as _ssl
from email.mime.text import MIMEText
from email import policy as _policy
from email.header import Header
from email.utils import formataddr
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import urlparse, parse_qs, unquote

BASE = os.path.dirname(os.path.abspath(__file__))
DB_PATH = os.path.join(BASE, "chat.db")
FILE_DIR = os.path.join(BASE, "files")
HOST = os.environ.get("CHAT_HOST", "127.0.0.1")
PORT = int(os.environ.get("CHAT_PORT", "8000"))

# ---- 邮件验证码 ----
SMTP_HOST = os.environ.get("SMTP_HOST", "")
SMTP_PORT = int(os.environ.get("SMTP_PORT", "465"))
SMTP_USER = os.environ.get("SMTP_USER", "")
SMTP_PASS = os.environ.get("SMTP_PASS", "")
SMTP_FROM = os.environ.get("SMTP_FROM", "") or SMTP_USER
SMTP_SSL = os.environ.get("SMTP_SSL", "1") != "0"
SMTP_TLS = os.environ.get("SMTP_TLS", "1") != "0"
SMTP_NAME = os.environ.get("SMTP_NAME", "TiuTiu")
DEV_MODE = os.environ.get("CHAT_DEV", "0") == "1"
CODE_TTL = 300            # 验证码有效期 5 分钟
CODE_RESEND = 60          # 重发间隔
CODE_HOURLY = 5           # 每邮箱每小时上限

# ---- 撤回 / 管理 ----
RECALL_WINDOW = 120       # 自己撤回消息的时限（秒）
SERVICE_USERNAME = "tiutiu_service"   # 官方服务号账号
SERVICE_NICK = "TiuTiu服务"
ADMIN_USERNAME = os.environ.get("CHAT_ADMIN", "admin")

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

CREATE TABLE IF NOT EXISTS reports(
  id          INTEGER PRIMARY KEY AUTOINCREMENT,
  msg_id      INTEGER NOT NULL,
  chat_id     INTEGER NOT NULL,
  reporter_id INTEGER NOT NULL,
  reason      TEXT,
  status      TEXT DEFAULT 'pending',
  created_at  INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_report_status ON reports(status, id);

CREATE TABLE IF NOT EXISTS favorites(
  id          INTEGER PRIMARY KEY AUTOINCREMENT,
  user_id     INTEGER NOT NULL,
  msg_id      INTEGER NOT NULL,
  chat_id     INTEGER NOT NULL,
  sender_id   INTEGER NOT NULL,
  type        TEXT NOT NULL,
  content     TEXT,
  file_id     TEXT,
  created_at  INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_fav_user ON favorites(user_id, id);

CREATE TABLE IF NOT EXISTS email_codes(
  id          INTEGER PRIMARY KEY AUTOINCREMENT,
  email       TEXT NOT NULL,
  code        TEXT NOT NULL,
  expires_at  INTEGER NOT NULL,
  used        INTEGER DEFAULT 0,
  created_at  INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_code_email ON email_codes(email, id);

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
    # 迁移：老库补 email 列
    cols = [r["name"] for r in c.execute("PRAGMA table_info(users)").fetchall()]
    if "email" not in cols:
        c.execute("ALTER TABLE users ADD COLUMN email TEXT")
    if "role" not in cols:
        c.execute("ALTER TABLE users ADD COLUMN role TEXT DEFAULT 'user'")
    if "banned" not in cols:
        c.execute("ALTER TABLE users ADD COLUMN banned INTEGER DEFAULT 0")
    if "ban_reason" not in cols:
        c.execute("ALTER TABLE users ADD COLUMN ban_reason TEXT DEFAULT ''")
    if "ban_until" not in cols:
        c.execute("ALTER TABLE users ADD COLUMN ban_until INTEGER DEFAULT 0")
    if "muted" not in cols:
        c.execute("ALTER TABLE users ADD COLUMN muted INTEGER DEFAULT 0")
    if "number" not in cols:
        c.execute("ALTER TABLE users ADD COLUMN number TEXT")
    if "gender" not in cols:
        c.execute("ALTER TABLE users ADD COLUMN gender TEXT DEFAULT ''")
    if "profile_done" not in cols:
        c.execute("ALTER TABLE users ADD COLUMN profile_done INTEGER DEFAULT 0")
        # 老账号视为已完成
        c.execute("UPDATE users SET profile_done=1")
    c.execute("CREATE UNIQUE INDEX IF NOT EXISTS idx_user_number "
              "ON users(number) WHERE number IS NOT NULL AND number<>''")

    c.execute("""CREATE TABLE IF NOT EXISTS notices(
        id          INTEGER PRIMARY KEY AUTOINCREMENT,
        title       TEXT DEFAULT '',
        body        TEXT DEFAULT '',
        sender_id   INTEGER DEFAULT 0,
        created_at  INTEGER DEFAULT 0
    )""")
    c.execute("""CREATE TABLE IF NOT EXISTS notice_reads(
        notice_id   INTEGER NOT NULL,
        user_id     INTEGER NOT NULL,
        read_at     INTEGER DEFAULT 0,
        PRIMARY KEY(notice_id, user_id)
    )""")

    ucols = [r["name"] for r in c.execute("PRAGMA table_info(users)").fetchall()]
    if "email" not in ucols:
        c.execute("ALTER TABLE users ADD COLUMN email TEXT DEFAULT ''")
    if "mute_reason" not in ucols:
        c.execute("ALTER TABLE users ADD COLUMN mute_reason TEXT DEFAULT ''")
    if "mute_until" not in ucols:
        c.execute("ALTER TABLE users ADD COLUMN mute_until INTEGER DEFAULT 0")
    if "deleted" not in ucols:
        c.execute("ALTER TABLE users ADD COLUMN deleted INTEGER DEFAULT 0")

    ccols = [r["name"] for r in c.execute("PRAGMA table_info(chats)").fetchall()]
    if "notice" not in ccols:
        c.execute("ALTER TABLE chats ADD COLUMN notice TEXT DEFAULT ''")
    if "notice_at" not in ccols:
        c.execute("ALTER TABLE chats ADD COLUMN notice_at INTEGER DEFAULT 0")

    mcols = [r["name"] for r in c.execute("PRAGMA table_info(messages)").fetchall()]
    if "recalled" not in mcols:
        c.execute("ALTER TABLE messages ADD COLUMN recalled INTEGER DEFAULT 0")
    if "recall_reason" not in mcols:
        c.execute("ALTER TABLE messages ADD COLUMN recall_reason TEXT DEFAULT ''")
    if "recalled_by" not in mcols:
        c.execute("ALTER TABLE messages ADD COLUMN recalled_by INTEGER DEFAULT 0")
    c.execute("CREATE UNIQUE INDEX IF NOT EXISTS idx_user_email "
              "ON users(email) WHERE email IS NOT NULL AND email<>''")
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
    d = {
        "id": r["id"],
        "username": r["username"],
        "nickname": r["nickname"],
        "avatar": r["avatar"] or "",
    }
    keys = r.keys()
    if "gender" in keys:
        d["gender"] = r["gender"] or ""
    if "profile_done" in keys:
        d["profile_done"] = int(r["profile_done"] or 0)
    if "number" in keys:
        num = r["number"] or ""
        d["number"] = num
        # 特殊账号用 S0/S1/S2/S3 存储，显示成 #0 #1 #2 #3
        if num.startswith("S"):
            d["no"] = num[1:]
        else:
            d["no"] = num
    if "role" in keys:
        d["role"] = r["role"] or "user"
    if "banned" in keys:
        d["banned"] = int(r["banned"] or 0)
        d["muted"] = int(r["muted"] or 0) if "muted" in keys else 0
        d["ban_reason"] = r["ban_reason"] or ""
        d["ban_until"] = int(r["ban_until"] or 0)
    return d


def row_msg(r) -> dict:
    recalled = int(r["recalled"] or 0) if "recalled" in r.keys() else 0
    d = {
        "id": r["id"],
        "chat_id": r["chat_id"],
        "sender_id": r["sender_id"],
        "type": r["type"],
        "content": r["content"],
        "file_id": r["file_id"] or "",
        "created_at": r["created_at"],
        "recalled": recalled,
        "sender_nick": (r["sender_nick"] if "sender_nick" in r.keys() else "") or "",
    }
    if recalled:
        d["recall_reason"] = (r["recall_reason"] or "") if "recall_reason" in r.keys() else ""
        d["type"] = "recalled"
        d["content"] = d["recall_reason"] or "消息已被撤回"
        d["file_id"] = ""
    return d




# --------------------------------------------------------------------------
#  TiuTiu 服务号
# --------------------------------------------------------------------------
def ensure_service_account():
    """确保官方服务号存在，返回其 user id"""
    c = conn()
    r = c.execute("SELECT id FROM users WHERE username=?", (SERVICE_USERNAME,)).fetchone()
    if r:
        c.close()
        return r["id"]
    salt = secrets.token_hex(16)
    cur = c.execute(
        "INSERT INTO users(username,nickname,salt,pwd,role,created_at) VALUES(?,?,?,?,?,?)",
        (SERVICE_USERNAME, SERVICE_NICK, salt,
         hash_pwd(secrets.token_hex(16), salt), "service", now()))
    c.commit()
    uid = cur.lastrowid
    c.close()
    return uid


SERVICE_HELP = (
    "TiuTiu服务 · 帮助\n"
    "\n"
    "直接回复数字或关键词：\n"
    "1  如何注册账号\n"
    "2  登录不上怎么办\n"
    "3  忘记密码\n"
    "4  发送失败 / 提示禁言\n"
    "5  文件与图片限制\n"
    "6  举报与申诉\n"
    "\n"
    "其他问题直接留言，管理员会看到。"
)


def bot_reply(text: str) -> str:
    t = (text or "").strip().lower()
    if not t:
        return SERVICE_HELP
    if t in ("1", "注册") or "注册" in t:
        return ("注册账号需要管理员开通。\n\n"
                "· 打开「TiuTiu 注册器」→ 管理后台 → 新建账号\n"
                "· 输入用户名（3-32 位字母数字下划线）和密码（≥6 位）\n"
                "· 创建后即可在 TiuTiu 客户端登录\n\n"
                "自助注册暂未开放。")
    if t in ("2", "登录") or "登录" in t or "登录不上" in t:
        return ("登录不上的常见原因：\n\n"
                "· 账号或密码错误（区分大小写）\n"
                "· 账号被封禁 → 会提示原因和解封时间\n"
                "· 网络不通 → 换个网络或稍后重试\n\n"
                "如果都排除还不行，把用户名发我，帮你查。")
    if t in ("3", "密码") or "忘记密码" in t or "改密码" in t:
        return ("密码暂不支持自助重置。\n\n"
                "请联系管理员提供用户名，重置后会给你一个新密码。")
    if t in ("4", "禁言") or "禁言" in t or "发不出" in t or "发送失败" in t:
        return ("发送失败的两种情况：\n\n"
                "· 提示「你已被禁言」→ 账号处于只读状态，可看不能发\n"
                "· 提示「账号已被封禁」→ 完全不能使用，登录也会被拒\n\n"
                "对处理有异议可以直接在这里留言申诉。")
    if t in ("5", "文件") or "文件" in t or "图片" in t or "大小" in t:
        return ("文件与图片限制：\n\n"
                "· 单个文件最大 32 MB\n"
                "· 图片支持 JPG / PNG / GIF / WebP\n"
                "· 表情包 12 张内置，首次发送会自动上传\n"
                "· 文本单条最多 4000 字")
    if t in ("6", "举报") or "举报" in t or "申诉" in t:
        return ("举报与申诉：\n\n"
                "· 长按别人的消息 → 举报 → 选择原因\n"
                "· 管理员会在管理端「举报待审」里处理\n"
                "· 被误处理的可以在这里留言说明情况")
    if "人工" in t or "客服" in t or "管理员" in t:
        return "已记录你的留言，管理员上线后会查看。\n你也可以继续描述具体问题。"
    if "你好" in t or "hi" in t or "hello" in t or "在吗" in t:
        return "你好，我是 TiuTiu服务。\n回复「帮助」查看常见问题，或直接描述你的问题。"
    if "帮助" in t or "help" in t or t == "?":
        return SERVICE_HELP

    return ("收到你的留言：「" + (text or "")[:40] + "」\n\n"
            "管理员会尽快查看。\n回复「帮助」查看常见问题，"
            "输入 1-6 查看具体说明。")



# --------------------------------------------------------------------------
#  账号编号：8 位数字，Mialow=0 Natity=1 TiuTiu=2 预留 3，其余从 4 开始
# --------------------------------------------------------------------------
SPECIAL_NUMBERS = {"Mialow": "S0", "Natity": "S1", "TiuTiu": "S2", "tiutiu_service": "S3"}
NUMBER_START = 0


def next_number(c) -> str:
    """取下一个可用编号"""
    n = NUMBER_START
    while True:
        cand = f"{n:08d}"
        if not c.execute("SELECT 1 FROM users WHERE number=?", (cand,)).fetchone():
            return cand
        n += 1


def assign_number(c, uid, prefer: str = "") -> str:
    num = prefer
    if not num:
        num = next_number(c)
    c.execute("UPDATE users SET number=? WHERE id=?", (num, uid))
    c.commit()
    return num




NAME_RE = re.compile(r"[^\s\x00-\x1f]{2,32}")

OFFICIAL_GROUP_TITLE = "TiuTiu 用户群"


def ensure_official_group():
    """官方群：所有新注册用户自动加入"""
    sid = ensure_service_account()
    c = conn()
    r = c.execute("SELECT id FROM chats WHERE type='group' AND title=?",
                  (OFFICIAL_GROUP_TITLE,)).fetchone()
    if r:
        cid = r["id"]
    else:
        t = now()
        cur = c.execute(
            "INSERT INTO chats(type,title,owner_id,created_at,updated_at) "
            "VALUES('group',?,?,?,?)", (OFFICIAL_GROUP_TITLE, sid, t, t))
        cid = cur.lastrowid
        c.execute("INSERT OR IGNORE INTO chat_members(chat_id,user_id,joined_at) VALUES(?,?,?)",
                  (cid, sid, t))
        c.execute(
            "INSERT INTO messages(chat_id,sender_id,type,content,file_id,created_at) "
            "VALUES(?,?,?,?,?,?)",
            (cid, sid, "system", "官方群已创建，新用户会自动加入。", "", t))
        c.commit()
        print("created official group", cid, flush=True)
    c.close()
    return cid


def join_official_group(uid):
    try:
        cid = ensure_official_group()
        c = conn()
        existed = c.execute(
            "SELECT 1 FROM chat_members WHERE chat_id=? AND user_id=?", (cid, uid)).fetchone()
        c.execute("INSERT OR IGNORE INTO chat_members(chat_id,user_id,joined_at) VALUES(?,?,?)",
                  (cid, uid, now()))
        if not existed:
            u = c.execute("SELECT nickname FROM users WHERE id=?", (uid,)).fetchone()
            nick = u["nickname"] if u else "新成员"
            t = now()
            c.execute(
                "INSERT INTO messages(chat_id,sender_id,type,content,file_id,created_at) "
                "VALUES(?,?,?,?,?,?)",
                (cid, uid, "system", f"{nick} 加入了群聊", "", t))
            c.execute("UPDATE chats SET updated_at=? WHERE id=?", (t, cid))
        c.commit()
        c.close()
        return cid
    except Exception:
        import traceback; traceback.print_exc()
        return 0

# --------------------------------------------------------------------------
#  业务
# --------------------------------------------------------------------------


# --------------------------------------------------------------------------
#  邮件验证码
# --------------------------------------------------------------------------
EMAIL_RE = re.compile(r"^[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}$")


def smtp_ready() -> bool:
    return bool(SMTP_HOST and SMTP_USER and SMTP_PASS)


def send_mail(to_addr: str, subject: str, body: str) -> None:
    """同步发送，失败抛异常"""
    from email.message import EmailMessage
    from email.utils import formataddr

    msg = EmailMessage()
    msg["Subject"] = subject
    msg["From"] = formataddr((SMTP_NAME or "TiuTiu", SMTP_FROM))
    msg["To"] = to_addr
    msg.set_content(body, charset="utf-8")

    if SMTP_SSL:
        ctx = _ssl.create_default_context()
        with smtplib.SMTP_SSL(SMTP_HOST, SMTP_PORT, context=ctx, timeout=20) as s:
            s.ehlo()
            s.login(SMTP_USER, SMTP_PASS)
            s.sendmail(SMTP_FROM, [to_addr], msg.as_string())
    else:
        with smtplib.SMTP(SMTP_HOST, SMTP_PORT, timeout=20) as s:
            s.ehlo()
            if SMTP_TLS:
                s.starttls(context=_ssl.create_default_context())
                s.ehlo()
            s.login(SMTP_USER, SMTP_PASS)
            s.sendmail(SMTP_FROM, [to_addr], msg.as_string())


class Api:
    def __init__(self, h):
        self.h = h
        self.c = conn()

    # ---------- 认证 ----------
    def register(self, d):
        u = (d.get("name") or d.get("username") or "").strip()
        p = d.get("password") or ""
        nick = u[:32]
        if not NAME_RE.fullmatch(nick):
            return 400, "BAD_NAME", "名字需要 2-32 个字符，不能包含空格"
        if len(p) < 6:
            return 400, "BAD_PASSWORD", "密码至少 6 位"
        salt = secrets.token_hex(16)
        uname = "u" + secrets.token_hex(4)
        try:
            self.c.execute(
                "INSERT INTO users(username,nickname,salt,pwd,created_at) VALUES(?,?,?,?,?)",
                (uname, nick, salt, hash_pwd(p, salt), now()),
            )
            self.c.commit()
        except sqlite3.IntegrityError:
            return 400, "RETRY", "请重试"
        uid = self.c.execute("SELECT id FROM users WHERE username=?", (uname,)).fetchone()["id"]
        try:
            assign_number(self.c, uid)
        except Exception:
            pass
        try:
            join_official_group(uid)
        except Exception:
            pass
        try:
            self._service_chat(uid)
            self._service_send(uid,
                "注册成功 🎉\n\n"
                "欢迎你，" + nick + "！\n"
                "账号：" + u + "\n\n"
                "· 加好友：通讯录 → 右上角添加，搜用户名\n"
                "· 有问题直接在这里回复，输入「帮助」看说明")
        except Exception:
            import traceback; traceback.print_exc()
        return 200, "OK", {"token": self._token(uid), "user": self._user(uid)}

    def login(self, d):
        u = (d.get("username") or "").strip()
        p = d.get("password") or ""
        if u.startswith("#"):
            u = u[1:].strip()
        u = u[:32]
        r = None
        if u.isdigit():
            # 1-3 位数字视为特殊账号（#0-#3），8 位为普通 TiuTiu号
            if len(u) < 8:
                r = self.c.execute("SELECT * FROM users WHERE number=?", ("S" + u,)).fetchone()
                if not r:
                    r = self.c.execute("SELECT * FROM users WHERE number=?",
                                       (u.rjust(8, "0"),)).fetchone()
            else:
                r = self.c.execute("SELECT * FROM users WHERE number=?",
                                   (u.rjust(8, "0"),)).fetchone()
        if not r or hash_pwd(p, r["salt"]) != r["pwd"]:
            return 401, "BAD_CREDENTIALS", "TiuTiu号或密码错误"
        if int(r["banned"] or 0):
            reason = r["ban_reason"] or "违反社区规范"
            until = int(r["ban_until"] or 0)
            tip = f"账号已被封禁：{reason}"
            if until:
                tip += f"（解封时间 {time.strftime('%Y-%m-%d %H:%M', time.localtime(until))}）"
            return 403, "ACCOUNT_BANNED", tip
        self.c.execute("UPDATE users SET last_seen=? WHERE id=?", (now(), r["id"]))
        self.c.commit()
        if (r["role"] or "") != "service":
            try:
                self._service_chat(r["id"])
                self._service_send(r["id"],
                    "登录成功 ✅\n"
                    + time.strftime("%Y-%m-%d %H:%M:%S", time.localtime())
                    + "\n如果不是你本人操作，请立即修改密码。\n"
                    "回复「帮助」查看常见问题。")
            except Exception:
                import traceback; traceback.print_exc()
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


    # ---------- 邮箱验证码 ----------
    def email_request(self, d):
        email = (d.get("email") or "").strip().lower()[:120]
        if not EMAIL_RE.match(email):
            return 400, "BAD_EMAIL", "邮箱格式不正确"

        t = now()
        last = self.c.execute(
            "SELECT created_at FROM email_codes WHERE email=? ORDER BY id DESC LIMIT 1",
            (email,)).fetchone()
        if last and t - last["created_at"] < CODE_RESEND:
            wait = CODE_RESEND - (t - last["created_at"])
            return 429, "TOO_SOON", f"请 {wait} 秒后再试"

        hour = self.c.execute(
            "SELECT COUNT(*) c FROM email_codes WHERE email=? AND created_at>?",
            (email, t - 3600)).fetchone()["c"]
        if hour >= CODE_HOURLY:
            return 429, "TOO_MANY", "该邮箱请求过于频繁，请稍后再试"

        code = "%06d" % random.randint(0, 999999)
        self.c.execute(
            "INSERT INTO email_codes(email,code,expires_at,created_at) VALUES(?,?,?,?)",
            (email, code, t + CODE_TTL, t))
        self.c.commit()

        if not smtp_ready():
            if DEV_MODE:
                return 200, "OK", {"sent": False, "dev_code": code,
                                   "expires_in": CODE_TTL,
                                   "note": "服务端未配置 SMTP，开发模式下直接返回验证码"}
            return 503, "EMAIL_UNAVAILABLE", "邮件服务暂未配置，请使用账号密码登录"

        body = (f"你的 TiuTiu 登录验证码是：{code}\n\n"
                f"有效期 {CODE_TTL // 60} 分钟，请勿转发给他人。\n"
                f"如果这不是你本人的操作，请忽略本邮件。")
        try:
            send_mail(email, "TiuTiu 登录验证码", body)
        except Exception as e:
            print(f"[mail-fail] {email} code={code} err={e}", flush=True)
            return 502, "MAIL_FAILED", f"邮件发送失败：{e}"

        return 200, "OK", {"sent": True, "expires_in": CODE_TTL,
                           "resend_in": CODE_RESEND}


    def _verify_email_code(self, email, code):
        """校验并消费验证码，成功返回 True"""
        row = self.c.execute(
            "SELECT * FROM email_codes WHERE email=? AND code=? ORDER BY id DESC LIMIT 1",
            (email, code)).fetchone()
        if not row:
            return False, "验证码不正确"
        if int(row["expires_at"]) < now():
            return False, "验证码已过期，请重新获取"
        # 消费掉
        self.c.execute("DELETE FROM email_codes WHERE id=?", (row["id"],))
        self.c.commit()
        return True, ""

    def email_register(self, d):
        email = (d.get("email") or "").strip().lower()[:120]
        code = (d.get("code") or "").strip()[:10]
        name = (d.get("name") or "").strip()[:32]
        pwd = d.get("password") or ""

        if not EMAIL_RE.match(email):
            return 400, "BAD_EMAIL", "邮箱格式不正确"
        if not NAME_RE.fullmatch(name):
            return 400, "BAD_NAME", "名字需要 2-32 个字符，不能包含空格"
        if len(pwd) < 6:
            return 400, "BAD_PASSWORD", "密码至少 6 位"
        if self.c.execute(
                "SELECT 1 FROM users WHERE email=? AND COALESCE(deleted,0)=0",
                (email,)).fetchone():
            return 400, "EMAIL_TAKEN", "该邮箱已注册，请直接登录或找回密码"

        ok, msg = self._verify_email_code(email, code)
        if not ok:
            return 400, "BAD_CODE", msg

        salt = secrets.token_hex(16)
        uname = "u" + secrets.token_hex(4)
        try:
            self.c.execute(
                "INSERT INTO users(username,nickname,salt,pwd,created_at,email) "
                "VALUES(?,?,?,?,?,?)",
                (uname, name, salt, hash_pwd(pwd, salt), now(), email))
            self.c.commit()
        except sqlite3.IntegrityError:
            return 400, "RETRY", "请重试"

        uid = self.c.execute("SELECT id FROM users WHERE username=?", (uname,)).fetchone()["id"]
        try:
            assign_number(self.c, uid)
        except Exception:
            pass
        try:
            join_official_group(uid)
        except Exception:
            pass
        try:
            self._service_chat(uid)
            u = self._user(uid)
            self._service_send(uid,
                "注册成功 🎉\n\n"
                "你的名字：" + name + "\n"
                "你的 TiuTiu号：#" + (u.get("no") or "") + "\n\n"
                "TiuTiu号 是登录用的，请记好。\n"
                "回复「帮助」查看使用说明")
        except Exception:
            pass

        user = self._user(uid)
        return 200, "OK", {"token": self._token(uid), "user": user}

    def email_reset(self, d):
        email = (d.get("email") or "").strip().lower()[:120]
        code = (d.get("code") or "").strip()[:10]
        pwd = (d.get("password") or "")

        if not EMAIL_RE.match(email):
            return 400, "BAD_EMAIL", "邮箱格式不正确"
        if len(pwd) < 6:
            return 400, "BAD_PASSWORD", "新密码至少 6 位"

        row = self.c.execute(
            "SELECT * FROM users WHERE email=? AND COALESCE(deleted,0)=0",
            (email,)).fetchone()
        if not row:
            return 404, "NOT_FOUND", "该邮箱没有注册账号"

        ok, msg = self._verify_email_code(email, code)
        if not ok:
            return 400, "BAD_CODE", msg

        salt = secrets.token_hex(16)
        self.c.execute("UPDATE users SET salt=?, pwd=? WHERE id=?",
                       (salt, hash_pwd(pwd, salt), row["id"]))
        self.c.execute("DELETE FROM tokens WHERE user_id=?", (row["id"],))
        self.c.commit()

        user = self._user(row["id"])
        return 200, "OK", {"user": user, "no": user.get("no")}

    def email_login(self, d):
        email = (d.get("email") or "").strip().lower()[:120]
        code = (d.get("code") or "").strip()
        if not EMAIL_RE.match(email):
            return 400, "BAD_EMAIL", "邮箱格式不正确"
        if not re.fullmatch(r"\d{6}", code):
            return 400, "BAD_CODE", "验证码为 6 位数字"

        row = self.c.execute(
            "SELECT * FROM email_codes WHERE email=? AND used=0 ORDER BY id DESC LIMIT 1",
            (email,)).fetchone()
        if not row:
            return 400, "NO_CODE", "请先获取验证码"
        if row["expires_at"] < now():
            return 400, "CODE_EXPIRED", "验证码已过期，请重新获取"
        if not hmac.compare_digest(row["code"], code):
            return 400, "CODE_WRONG", "验证码不正确"

        self.c.execute("UPDATE email_codes SET used=1 WHERE id=?", (row["id"],))
        self.c.commit()

        u = self.c.execute("SELECT * FROM users WHERE email=?", (email,)).fetchone()
        if not u:
            # 自动注册
            local = email.split("@")[0]
            nickname = re.sub(r"[^0-9A-Za-z_\u4e00-\u9fa5]", "", local)[:15] or "用户"
            base_user = re.sub(r"[^0-9A-Za-z_]", "", local)[:24] or "user"
            uname = base_user
            n = 0
            while self.c.execute("SELECT 1 FROM users WHERE username=?", (uname,)).fetchone():
                n += 1
                uname = f"{base_user}{n}"
                if n > 999:
                    uname = "u" + secrets.token_hex(4)
                    break
            salt = secrets.token_hex(16)
            self.c.execute(
                "INSERT INTO users(username,nickname,email,salt,pwd,created_at) "
                "VALUES(?,?,?,?,?,?)",
                (uname, nickname, email, salt, hash_pwd(secrets.token_hex(16), salt), now()))
            self.c.commit()
            u = self.c.execute("SELECT * FROM users WHERE email=?", (email,)).fetchone()

        self.c.execute("UPDATE users SET last_seen=? WHERE id=?", (now(), u["id"]))
        self.c.commit()
        return 200, "OK", {"token": self._token(u["id"]), "user": self._user(u["id"]),
                           "registered": bool(not u["created_at"] is None)}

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
        gender = (d.get("gender") or "").strip()
        if gender in ("male", "female", "secret"):
            self.c.execute("UPDATE users SET gender=? WHERE id=?", (gender, uid))

        if avatar is not None:
            avatar = avatar.strip()[:200]
            if avatar and not (
                avatar.startswith("/api/files/")
                or avatar.startswith("http://")
                or avatar.startswith("https://")
            ):
                return 400, "BAD_AVATAR", "头像地址不合法"
            self.c.execute("UPDATE users SET avatar=? WHERE id=?", (avatar, uid))
        if d.get("profile_done"):
            self.c.execute("UPDATE users SET profile_done=1 WHERE id=?", (uid,))
        self.c.commit()
        return 200, "OK", self._user(uid)

    def search(self, uid, q):
        q = (q or "").strip()
        if not q:
            return 200, "OK", []
        has_hash = q.startswith("#")
        raw = q[1:].strip() if has_hash else q
        if not raw:
            return 200, "OK", []

        exact = []
        if raw.isdigit():
            if len(raw) < 8:
                exact = ["S" + raw, raw.rjust(8, "0")]
            else:
                exact = [raw.rjust(8, "0")]

        like = f"%{raw}%"
        if has_hash or raw.isdigit():
            # 只按 TiuTiu号 查
            conds = ["number = ?" for _ in exact]
            params = list(exact)
            if not exact:
                conds, params = ["number LIKE ?"], [like]
            sql = ("SELECT * FROM users WHERE COALESCE(deleted,0)=0 AND id<>? "
                   "AND (" + " OR ".join(conds) + ") ORDER BY number LIMIT 40")
            rows = self.c.execute(sql, tuple([uid] + params)).fetchall()
            if not rows and raw.isdigit():
                rows = self.c.execute(
                    "SELECT * FROM users WHERE COALESCE(deleted,0)=0 AND id<>? "
                    "AND number LIKE ? ORDER BY number LIMIT 40",
                    (uid, f"%{raw}%")).fetchall()
        else:
            rows = self.c.execute(
                "SELECT * FROM users WHERE COALESCE(deleted,0)=0 AND id<>? "
                "AND (nickname LIKE ? OR username LIKE ?) ORDER BY nickname LIMIT 40",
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
            "SELECT m.*, u.nickname AS sender_nick FROM messages m "
            "LEFT JOIN users u ON u.id=m.sender_id "
            "WHERE m.chat_id=? ORDER BY m.id DESC LIMIT 1", (cid,)).fetchone()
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
            "notice": (c["notice"] or "") if "notice" in c.keys() else "",
            "notice_at": int(c["notice_at"] or 0) if "notice_at" in c.keys() else 0,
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
                "SELECT m.*, u.nickname AS sender_nick FROM messages m LEFT JOIN users u ON u.id=m.sender_id "
            "WHERE m.chat_id=? AND m.id>? ORDER BY m.id ASC LIMIT ?",
                (cid, int(after), limit)).fetchall()
        elif before:
            rows = self.c.execute(
                "SELECT m.*, u.nickname AS sender_nick FROM messages m LEFT JOIN users u ON u.id=m.sender_id "
            "WHERE m.chat_id=? AND m.id<? ORDER BY m.id DESC LIMIT ?",
                (cid, int(before), limit)).fetchall()
            rows = list(reversed(rows))
        else:
            rows = self.c.execute(
                "SELECT m.*, u.nickname AS sender_nick FROM messages m LEFT JOIN users u ON u.id=m.sender_id "
            "WHERE m.chat_id=? ORDER BY m.id DESC LIMIT ?",
                (cid, limit)).fetchall()
            rows = list(reversed(rows))
        return 200, "OK", [row_msg(r) for r in rows]

    def send(self, uid, cid, d):
        if not self._is_member(cid, uid):
            return 403, "NOT_MEMBER", "不在该会话中"
        mrow = self.c.execute("SELECT muted, banned FROM users WHERE id=?", (uid,)).fetchone()
        if mrow and int(mrow["banned"] or 0):
            return 403, "ACCOUNT_BANNED", "账号已被封禁，无法发送消息"
        if mrow and int(mrow["muted"] or 0):
            return 403, "MUTED", "你已被禁言，暂时不能发送消息"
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
        try:
            self._maybe_bot_reply(uid, cid, content if mtype == "text" else "[非文本消息]")
        except Exception:
            pass
        r = self.c.execute("SELECT m.*, u.nickname AS sender_nick FROM messages m "
                           "LEFT JOIN users u ON u.id=m.sender_id WHERE m.id=?", (cur.lastrowid,)).fetchone()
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



    # ---------- 服务号 ----------
    def _service_id(self):
        return ensure_service_account()

    def _service_chat(self, uid):
        """确保与用户的服务会话存在，返回 chat_id"""
        sid = self._service_id()
        row = self.c.execute("""
            SELECT c.id FROM chats c
            JOIN chat_members a ON a.chat_id=c.id AND a.user_id=?
            JOIN chat_members b ON b.chat_id=c.id AND b.user_id=?
            WHERE c.type='private' LIMIT 1
        """, (uid, sid)).fetchone()
        if row:
            return row["id"]
        t = now()
        cur = self.c.execute(
            "INSERT INTO chats(type,title,owner_id,created_at,updated_at) "
            "VALUES('private','',?,?,?)", (sid, t, t))
        cid = cur.lastrowid
        tjoin = now()
        self.c.execute("INSERT INTO chat_members(chat_id,user_id,joined_at) VALUES(?,?,?)",
                       (cid, sid, tjoin))
        self.c.execute("INSERT INTO chat_members(chat_id,user_id,joined_at) VALUES(?,?,?)",
                       (cid, uid, tjoin))
        self.c.commit()
        return cid

    def _service_send(self, uid, text):
        """服务号给用户发一条消息"""
        sid = self._service_id()
        cid = self._service_chat(uid)
        t = now()
        self.c.execute(
            "INSERT INTO messages(chat_id,sender_id,type,content,file_id,created_at) "
            "VALUES(?,?,?,?,?,?)", (cid, sid, "text", text, "", t))
        self.c.execute("UPDATE chats SET updated_at=? WHERE id=?", (t, cid))
        self.c.commit()
        return cid

    def _maybe_bot_reply(self, uid, cid, text):
        """用户给服务号发消息时自动回复"""
        sid = self._service_id()
        row = self.c.execute("""
            SELECT 1 FROM chat_members WHERE chat_id=? AND user_id=?
        """, (cid, sid)).fetchone()
        if not row:
            return
        reply = bot_reply(text)
        t = now()
        self.c.execute(
            "INSERT INTO messages(chat_id,sender_id,type,content,file_id,created_at) "
            "VALUES(?,?,?,?,?,?)", (cid, sid, "text", reply, "", t))
        self.c.execute("UPDATE chats SET updated_at=? WHERE id=?", (t, cid))
        self.c.commit()

    # ---------- 撤回 ----------
    def _is_admin(self, uid):
        r = self.c.execute("SELECT role FROM users WHERE id=?", (uid,)).fetchone()
        return bool(r) and (r["role"] or "") == "admin"

    def recall(self, uid, mid, d):
        r = self.c.execute("SELECT * FROM messages WHERE id=?", (mid,)).fetchone()
        if not r:
            return 404, "NOT_FOUND", "消息不存在"
        if not self._is_member(r["chat_id"], uid):
            return 403, "NOT_MEMBER", "不在该会话中"
        admin = self._is_admin(uid)
        if r["sender_id"] != uid and not admin:
            return 403, "FORBIDDEN", "只能撤回自己的消息"
        if int(r["recalled"] or 0):
            return 400, "ALREADY", "消息已撤回"
        if not admin and now() - r["created_at"] > RECALL_WINDOW:
            return 403, "TOO_LATE", f"超过 {RECALL_WINDOW // 60} 分钟不能撤回"

        reason = (d.get("reason") or "").strip()[:80]
        self.c.execute(
            "UPDATE messages SET recalled=1, recall_reason=?, recalled_by=? WHERE id=?",
            (reason, uid, mid))
        self.c.commit()
        return 200, "OK", {"id": mid, "recalled": 1, "reason": reason}

    # ---------- 收藏 ----------
    def favorite_add(self, uid, d):
        mid = int(d.get("message_id") or 0)
        r = self.c.execute("SELECT * FROM messages WHERE id=?", (mid,)).fetchone()
        if not r:
            return 404, "NOT_FOUND", "消息不存在"
        if not self._is_member(r["chat_id"], uid):
            return 403, "NOT_MEMBER", "不在该会话中"
        dup = self.c.execute(
            "SELECT id FROM favorites WHERE user_id=? AND msg_id=?", (uid, mid)).fetchone()
        if dup:
            return 200, "OK", {"id": dup["id"], "dup": True}
        cur = self.c.execute(
            "INSERT INTO favorites(user_id,msg_id,chat_id,sender_id,type,content,file_id,created_at) "
            "VALUES(?,?,?,?,?,?,?,?)",
            (uid, mid, r["chat_id"], r["sender_id"], r["type"],
             r["content"], r["file_id"] or "", now()))
        self.c.commit()
        return 200, "OK", {"id": cur.lastrowid}

    def favorite_list(self, uid):
        rows = self.c.execute(
            "SELECT * FROM favorites WHERE user_id=? ORDER BY id DESC LIMIT 300", (uid,)).fetchall()
        out = []
        for r in rows:
            out.append({
                "id": r["id"], "msg_id": r["msg_id"], "chat_id": r["chat_id"],
                "sender_id": r["sender_id"], "type": r["type"],
                "content": r["content"], "file_id": r["file_id"] or "",
                "created_at": r["created_at"],
            })
        return 200, "OK", out

    def favorite_delete(self, uid, fid):
        self.c.execute("DELETE FROM favorites WHERE id=? AND user_id=?", (fid, uid))
        self.c.commit()
        return 200, "OK", {}


    # ---------- 举报 ----------
    def report(self, uid, d):
        mid = int(d.get("message_id") or 0)
        r = self.c.execute("SELECT * FROM messages WHERE id=?", (mid,)).fetchone()
        if not r:
            return 404, "NOT_FOUND", "消息不存在"
        if not self._is_member(r["chat_id"], uid):
            return 403, "NOT_MEMBER", "不在该会话中"
        reason = (d.get("reason") or "违规内容").strip()[:80]
        dup = self.c.execute(
            "SELECT id FROM reports WHERE msg_id=? AND reporter_id=? AND status='pending'",
            (mid, uid)).fetchone()
        if dup:
            return 200, "OK", {"id": dup["id"], "dup": True}
        cur = self.c.execute(
            "INSERT INTO reports(msg_id,chat_id,reporter_id,reason,status,created_at) "
            "VALUES(?,?,?,?, 'pending', ?)",
            (mid, r["chat_id"], uid, reason, now()))
        self.c.commit()
        return 200, "OK", {"id": cur.lastrowid}

    def admin_reports(self, uid):
        if not self._is_admin(uid):
            return 403, "FORBIDDEN", "需要管理员权限"
        rows = self.c.execute(
            "SELECT * FROM reports WHERE status='pending' ORDER BY id DESC LIMIT 200").fetchall()
        out = []
        for r in rows:
            m = self.c.execute("SELECT * FROM messages WHERE id=?", (r["msg_id"],)).fetchone()
            reporter = self.c.execute("SELECT nickname, username FROM users WHERE id=?",
                                      (r["reporter_id"],)).fetchone()
            out.append({
                "id": r["id"], "msg_id": r["msg_id"], "chat_id": r["chat_id"],
                "reason": r["reason"], "created_at": r["created_at"],
                "reporter": (reporter["nickname"] if reporter else "?"),
                "sender_id": m["sender_id"] if m else 0,
                "type": m["type"] if m else "",
                "content": (m["content"] or "") if m else "",
                "recalled": int(m["recalled"] or 0) if m else 0,
            })
        return 200, "OK", out

    def admin_resolve_report(self, uid, rid, d):
        if not self._is_admin(uid):
            return 403, "FORBIDDEN", "需要管理员权限"
        r = self.c.execute("SELECT * FROM reports WHERE id=?", (rid,)).fetchone()
        if not r:
            return 404, "NOT_FOUND", "举报不存在"
        action = (d.get("action") or "ignore").strip()
        if action == "recall":
            reason = (d.get("reason") or "该消息审核不通过，已被管理员撤回").strip()[:80]
            self.c.execute(
                "UPDATE messages SET recalled=1, recall_reason=?, recalled_by=? WHERE id=?",
                (reason, uid, r["msg_id"]))
        self.c.execute("UPDATE reports SET status=? WHERE id=?", (action, rid))
        self.c.commit()
        return 200, "OK", {"id": rid, "action": action}



    # ---------- 服务号管理 ----------
    def admin_service_chats(self, uid):
        if not self._need_admin(uid):
            return 403, "FORBIDDEN", "需要管理员权限"
        sid = self._service_id()
        rows = self.c.execute("""
            SELECT c.* FROM chats c
            JOIN chat_members cm ON cm.chat_id = c.id AND cm.user_id = ?
            WHERE c.type='private'
            ORDER BY c.updated_at DESC LIMIT 200
        """, (sid,)).fetchall()

        out = []
        for r in rows:
            other = self.c.execute("""
                SELECT u.* FROM chat_members cm JOIN users u ON u.id = cm.user_id
                WHERE cm.chat_id=? AND u.id<>? LIMIT 1
            """, (r["id"], sid)).fetchone()
            last = self.c.execute(
                "SELECT * FROM messages WHERE chat_id=? ORDER BY id DESC LIMIT 1",
                (r["id"],)).fetchone()
            cnt = self.c.execute(
                "SELECT COUNT(*) c FROM messages WHERE chat_id=?", (r["id"],)).fetchone()["c"]
            out.append({
                "chat_id": r["id"],
                "user": row_user(other) if other else None,
                "message_count": cnt,
                "last": row_msg(last) if last else None,
            })
        return 200, "OK", out

    def admin_service_reply(self, uid, d):
        if not self._need_admin(uid):
            return 403, "FORBIDDEN", "需要管理员权限"
        cid = int(d.get("chat_id") or 0)
        text = (d.get("text") or "").strip()[:MAX_TEXT]
        if not cid or not text:
            return 400, "EMPTY", "内容不能为空"
        sid = self._service_id()
        if not self.c.execute("SELECT 1 FROM chat_members WHERE chat_id=? AND user_id=?",
                              (cid, sid)).fetchone():
            return 403, "NOT_SERVICE", "不是服务号会话"
        t = now()
        cur = self.c.execute(
            "INSERT INTO messages(chat_id,sender_id,type,content,file_id,created_at) "
            "VALUES(?,?,?,?,?,?)", (cid, sid, "text", text, "", t))
        self.c.execute("UPDATE chats SET updated_at=? WHERE id=?", (t, cid))
        self.c.commit()
        r = self.c.execute("SELECT m.*, u.nickname AS sender_nick FROM messages m "
                           "LEFT JOIN users u ON u.id=m.sender_id WHERE m.id=?", (cur.lastrowid,)).fetchone()
        return 200, "OK", row_msg(r)

    def admin_broadcast(self, uid, d):
        """以服务号身份给所有人发一条公告"""
        if not self._need_admin(uid):
            return 403, "FORBIDDEN", "需要管理员权限"
        text = (d.get("text") or "").strip()[:MAX_TEXT]
        if not text:
            return 400, "EMPTY", "内容不能为空"
        sid = self._service_id()
        users = self.c.execute(
            "SELECT id FROM users WHERE id<>? AND role<>'service'", (sid,)).fetchall()
        n = 0
        for u in users:
            cid = self._service_chat(u["id"])
            t = now()
            self.c.execute(
                "INSERT INTO messages(chat_id,sender_id,type,content,file_id,created_at) "
                "VALUES(?,?,?,?,?,?)", (cid, sid, "text", text, "", t))
            self.c.execute("UPDATE chats SET updated_at=? WHERE id=?", (t, cid))
            n += 1
        self.c.commit()
        return 200, "OK", {"sent": n}

    def admin_chats(self, uid, q):
        if not self._need_admin(uid):
            return 403, "FORBIDDEN", "需要管理员权限"
        ctype = (q.get("type", [""])[0] or "").strip()
        limit = min(int(q.get("limit", ["200"])[0] or 200), 500)

        if ctype in ("private", "group"):
            rows = self.c.execute(
                "SELECT * FROM chats WHERE type=? ORDER BY updated_at DESC LIMIT ?",
                (ctype, limit)).fetchall()
        else:
            rows = self.c.execute(
                "SELECT * FROM chats ORDER BY updated_at DESC LIMIT ?", (limit,)).fetchall()

        out = []
        for r in rows:
            members = self.c.execute("""
                SELECT u.id, u.nickname, u.username, u.avatar, u.role, u.number
                FROM chat_members cm JOIN users u ON u.id = cm.user_id
                WHERE cm.chat_id=?
            """, (r["id"],)).fetchall()
            names = [m["nickname"] or m["username"] for m in members]
            title = r["title"] or ("、".join(names[:3]) if names else "会话 " + str(r["id"]))
            cnt = self.c.execute(
                "SELECT COUNT(*) c FROM messages WHERE chat_id=?", (r["id"],)).fetchone()["c"]
            last = self.c.execute(
                "SELECT * FROM messages WHERE chat_id=? ORDER BY id DESC LIMIT 1",
                (r["id"],)).fetchone()
            out.append({
                "id": r["id"], "type": r["type"], "title": title,
                "owner_id": r["owner_id"], "updated_at": r["updated_at"],
                "members": [row_user(m) for m in members],
                "member_count": len(members),
                "message_count": cnt,
                "last": row_msg(last) if last else None,
            })
        return 200, "OK", out

    def admin_user_chats(self, uid, target):
        if not self._is_admin(uid):
            return 403, "FORBIDDEN", "需要管理员权限"
        rows = self.c.execute("""
            SELECT c.* FROM chats c
            JOIN chat_members cm ON cm.chat_id=c.id AND cm.user_id=?
            ORDER BY c.updated_at DESC LIMIT 100
        """, (target,)).fetchall()
        out = []
        for r in rows:
            last = self.c.execute(
                "SELECT * FROM messages WHERE chat_id=? ORDER BY id DESC LIMIT 1",
                (r["id"],)).fetchone()
            out.append({
                "id": r["id"], "type": r["type"], "title": r["title"],
                "updated_at": r["updated_at"],
                "last": row_msg(last) if last else None,
            })
        return 200, "OK", out

    # ---------- 管理员 ----------
    def _need_admin(self, uid):
        return self._is_admin(uid)

    def admin_overview(self, uid):
        if not self._need_admin(uid):
            return 403, "FORBIDDEN", "需要管理员权限"
        c = self.c
        users = c.execute("SELECT COUNT(*) c FROM users").fetchone()["c"]
        banned = c.execute("SELECT COUNT(*) c FROM users WHERE banned=1").fetchone()["c"]
        msgs = c.execute("SELECT COUNT(*) c FROM messages").fetchone()["c"]
        recalled = c.execute("SELECT COUNT(*) c FROM messages WHERE recalled=1").fetchone()["c"]
        chats = c.execute("SELECT COUNT(*) c FROM chats").fetchone()["c"]
        return 200, "OK", {"users": users, "banned": banned, "messages": msgs,
                           "recalled": recalled, "chats": chats}

    def admin_users(self, uid, q):
        if not self._need_admin(uid):
            return 403, "FORBIDDEN", "需要管理员权限"
        kw = (q.get("q", [""])[0] or "").strip()
        sort = (q.get("sort", ["number_asc"])[0] or "number_asc").strip()

        order = {
            "number_asc": "CASE WHEN number LIKE 'S%' THEN 0 ELSE 1 END ASC, "
                          "CASE WHEN number LIKE 'S%' THEN CAST(SUBSTR(number,2) AS INTEGER) "
                          "ELSE CAST(number AS INTEGER) END ASC",
            "number_desc": "CASE WHEN number LIKE 'S%' THEN 0 ELSE 1 END ASC, "
                           "CASE WHEN number LIKE 'S%' THEN CAST(SUBSTR(number,2) AS INTEGER) "
                           "ELSE CAST(number AS INTEGER) END DESC",
            "name_asc": "nickname COLLATE NOCASE ASC",
            "name_desc": "nickname COLLATE NOCASE DESC",
            "id_asc": "id ASC",
            "id_desc": "id DESC",
            "recent": "last_seen DESC",
        }.get(sort, "CAST(number AS INTEGER) ASC")

        if kw:
            rows = self.c.execute(
                "SELECT * FROM users WHERE COALESCE(deleted,0)=0 AND (username LIKE ? "
                "OR nickname LIKE ? OR number LIKE ?) ORDER BY " + order + " LIMIT 300",
                (f"%{kw}%", f"%{kw}%", f"%{kw}%")).fetchall()
        else:
            rows = self.c.execute(
                "SELECT * FROM users WHERE COALESCE(deleted,0)=0 ORDER BY "
                + order + " LIMIT 300").fetchall()
        return 200, "OK", [row_user(r) for r in rows]

    def admin_create_user(self, uid, d):
        if not self._need_admin(uid):
            return 403, "FORBIDDEN", "需要管理员权限"
        username = (d.get("name") or d.get("username") or "").strip()[:32]
        password = (d.get("password") or "").strip()
        nickname = (d.get("nickname") or username).strip()[:32] or username
        avatar = (d.get("avatar") or "").strip()[:200]
        want_no = (d.get("number") or "").strip()
        if not NAME_RE.fullmatch(nickname):
            return 400, "BAD_NAME", "名字需要 2-32 个字符，不能包含空格"
        if len(password) < 6:
            return 400, "BAD_PASSWORD", "密码至少 6 位"
        uname = "u" + secrets.token_hex(4)
        username = uname
        if not avatar.startswith("/api/files/") and not avatar.startswith("/api/avatar/"):
            avatar = ""

        number = None
        if want_no:
            if want_no.isdigit() and len(want_no) <= 8:
                number = want_no.rjust(8, "0")
            elif want_no.upper().startswith("S") and want_no[1:].isdigit():
                number = "S" + want_no[1:]
            else:
                return 400, "BAD_NUMBER", "TiuTiu号填 8 位数字，或 S0-S3"
            if self.c.execute("SELECT 1 FROM users WHERE number=?", (number,)).fetchone():
                return 400, "NUMBER_TAKEN", "这个 TiuTiu号已经被占用"

        salt = secrets.token_hex(16)
        cur = self.c.execute(
            "INSERT INTO users(username,nickname,salt,pwd,role,created_at,avatar,number) "
            "VALUES(?,?,?,?,?,?,?,?)",
            (username, nickname, salt, hash_pwd(password, salt), "user", now(),
             avatar, number))
        self.c.commit()
        new_id = cur.lastrowid
        if not number:
            try:
                assign_number(self.c, new_id)
            except Exception:
                pass
        try:
            join_official_group(new_id)
        except Exception:
            pass
        try:
            self._service_chat(new_id)
            self._service_send(new_id,
                "账号已开通 🎉\n\n"
                "用户名：" + username + "\n"
                "管理员已为你创建账号，现在可以在 TiuTiu 客户端登录。\n"
                "回复「帮助」查看使用说明。")
        except Exception:
            pass
        return 200, "OK", self._user(new_id)

    def admin_ban(self, uid, target, d):
        if not self._need_admin(uid):
            return 403, "FORBIDDEN", "需要管理员权限"
        if target == uid:
            return 400, "SELF", "不能封禁自己"
        r = self.c.execute("SELECT * FROM users WHERE id=?", (target,)).fetchone()
        if not r:
            return 404, "NOT_FOUND", "用户不存在"
        if (r["role"] or "") == "admin":
            return 403, "ADMIN", "不能封禁管理员"

        mode = (d.get("mode") or "").strip()
        if mode == "mute":
            minutes = int(d.get("minutes") or 0)
            reason = (d.get("reason") or "").strip()[:120]
            until = (now() + minutes * 60) if minutes > 0 else 0
            self.c.execute(
                "UPDATE users SET muted=1, mute_reason=?, mute_until=? WHERE id=?",
                (reason, until, target))
            self.c.commit()
            return 200, "OK", self._user(target)
        if mode == "unmute":
            self.c.execute(
                "UPDATE users SET muted=0, mute_reason='', mute_until=0 WHERE id=?",
                (target,))
            self.c.commit()
            return 200, "OK", self._user(target)
        if mode == "delete":
            return self.admin_delete_user(uid, target)

        banned = 1 if d.get("banned", True) else 0
        reason = (d.get("reason") or "").strip()[:120]
        days = int(d.get("days") or 0)
        until = (now() + days * 86400) if (banned and days > 0) else 0

        self.c.execute(
            "UPDATE users SET banned=?, ban_reason=?, ban_until=? WHERE id=?",
            (banned, reason, until, target))
        if banned:
            # 立刻踢下线
            self.c.execute("DELETE FROM tokens WHERE user_id=?", (target,))
        self.c.commit()
        return 200, "OK", self._user(target)


    def admin_delete_user(self, uid, target):
        if not self._need_admin(uid):
            return 403, "FORBIDDEN", "需要管理员权限"
        if target == uid:
            return 400, "SELF", "不能删除自己"
        r = self.c.execute("SELECT * FROM users WHERE id=?", (target,)).fetchone()
        if not r:
            return 404, "NOT_FOUND", "用户不存在"
        if (r["role"] or "") == "admin":
            return 403, "ADMIN", "不能删除管理员"

        name = r["nickname"] or r["username"]
        # 退出所有会话
        chats = self.c.execute(
            "SELECT chat_id FROM chat_members WHERE user_id=?", (target,)).fetchall()
        self.c.execute("DELETE FROM chat_members WHERE user_id=?", (target,))
        for row in chats:
            cid = row["chat_id"]
            left = self.c.execute(
                "SELECT COUNT(*) n FROM chat_members WHERE chat_id=?", (cid,)).fetchone()["n"]
            if left == 0:
                self.c.execute("DELETE FROM messages WHERE chat_id=?", (cid,))
                self.c.execute("DELETE FROM chats WHERE id=?", (cid,))
        self.c.execute("DELETE FROM tokens WHERE user_id=?", (target,))
        self.c.execute("DELETE FROM favorites WHERE user_id=?", (target,))
        self.c.execute(
            "UPDATE users SET deleted=1, banned=1, ban_reason=?, number=NULL, "
            "username=username||'_del_'||id WHERE id=?",
            (f"账号已被管理员删除（{name}）", target))
        self.c.commit()
        return 200, "OK", {"deleted": target}

    def admin_recall(self, uid, mid, d):
        if not self._need_admin(uid):
            return 403, "FORBIDDEN", "需要管理员权限"
        r = self.c.execute("SELECT * FROM messages WHERE id=?", (mid,)).fetchone()
        if not r:
            return 404, "NOT_FOUND", "消息不存在"
        reason = (d.get("reason") or "审核不通过").strip()[:80]
        self.c.execute(
            "UPDATE messages SET recalled=1, recall_reason=?, recalled_by=? WHERE id=?",
            (reason, uid, mid))
        self.c.commit()
        return 200, "OK", {"id": mid, "recalled": 1, "reason": reason}

    def admin_chat_messages(self, uid, cid, q):
        if not self._need_admin(uid):
            return 403, "FORBIDDEN", "需要管理员权限"
        limit = min(int(q.get("limit", ["100"])[0] or 100), 300)
        rows = self.c.execute(
            "SELECT m.*, u.nickname AS sender_nick FROM messages m LEFT JOIN users u ON u.id=m.sender_id "
            "WHERE m.chat_id=? ORDER BY m.id DESC LIMIT ?",
            (cid, limit)).fetchall()
        names = {}
        for m in self.c.execute(
                "SELECT id, nickname FROM users").fetchall():
            names[m["id"]] = m["nickname"]
        out = []
        for r in reversed(rows):
            d = row_msg(r)
            d["sender_nick"] = names.get(r["sender_id"], "用户" + str(r["sender_id"]))
            out.append(d)
        return 200, "OK", out


    # ---------- 群公告 / 成员 ----------
    # ---------- 通知公告 ----------
    def notices(self, uid):
        rows = self.c.execute(
            "SELECT n.* FROM notices n "
            "WHERE NOT EXISTS (SELECT 1 FROM notice_reads r "
            "                  WHERE r.notice_id=n.id AND r.user_id=?) "
            "ORDER BY n.id DESC LIMIT 20", (uid,)).fetchall()
        return 200, "OK", [{
            "id": r["id"],
            "title": r["title"] or "通知",
            "body": r["body"] or "",
            "created_at": r["created_at"],
        } for r in rows]

    def notice_read(self, uid, d):
        ids = d.get("ids") or []
        if not isinstance(ids, list):
            ids = []
        t = now()
        for nid in ids:
            try:
                self.c.execute(
                    "INSERT OR IGNORE INTO notice_reads(notice_id,user_id,read_at) VALUES(?,?,?)",
                    (int(nid), uid, t))
            except Exception:
                pass
        self.c.commit()
        return 200, "OK", {"read": len(ids)}

    def admin_notice(self, uid, d):
        if not self._need_admin(uid):
            return 403, "FORBIDDEN", "需要管理员权限"
        title = (d.get("title") or "").strip()[:40] or "通知"
        body = (d.get("body") or "").strip()[:500]
        if not body:
            return 400, "EMPTY", "内容不能为空"
        cur = self.c.execute(
            "INSERT INTO notices(title,body,sender_id,created_at) VALUES(?,?,?,?)",
            (title, body, uid, now()))
        self.c.commit()
        return 200, "OK", {"id": cur.lastrowid, "title": title, "body": body}


    def set_notice(self, uid, cid, d):
        chat = self.c.execute("SELECT * FROM chats WHERE id=?", (cid,)).fetchone()
        if not chat:
            return 404, "NOT_FOUND", "会话不存在"
        if not self._is_member(cid, uid):
            return 403, "NOT_MEMBER", "不在该会话中"
        admin = self._is_admin(uid)
        if not admin and chat["owner_id"] != uid:
            return 403, "FORBIDDEN", "只有群主可以设置公告"
        text = (d.get("notice") or "").strip()[:500]
        self.c.execute("UPDATE chats SET notice=?, notice_at=? WHERE id=?",
                       (text, now(), cid))
        self.c.commit()
        if text:
            t = now()
            self.c.execute(
                "INSERT INTO messages(chat_id,sender_id,type,content,file_id,created_at) "
                "VALUES(?,?,?,?,?,?)",
                (cid, uid, "system", "群公告已更新：" + text[:60], "", t))
            self.c.commit()
        return 200, "OK", {"notice": text}

    def kick_member(self, uid, cid, target, d):
        if not self._need_admin(uid):
            return 403, "FORBIDDEN", "需要管理员权限"
        if target == uid:
            return 400, "SELF", "不能移除自己"
        row = self.c.execute(
            "SELECT 1 FROM chat_members WHERE chat_id=? AND user_id=?", (cid, target)).fetchone()
        if not row:
            return 404, "NOT_FOUND", "该用户不在会话中"
        u = self.c.execute("SELECT nickname FROM users WHERE id=?", (target,)).fetchone()
        nick = u["nickname"] if u else "成员"
        self.c.execute("DELETE FROM chat_members WHERE chat_id=? AND user_id=?", (cid, target))
        t = now()
        self.c.execute(
            "INSERT INTO messages(chat_id,sender_id,type,content,file_id,created_at) "
            "VALUES(?,?,?,?,?,?)",
            (cid, uid, "system", f"{nick} 被管理员移出了群聊", "", t))
        self.c.execute("UPDATE chats SET updated_at=? WHERE id=?", (t, cid))
        self.c.commit()
        return 200, "OK", {"removed": target}


    # ---------- 群主转让 / 退群 ----------
    def transfer_owner(self, uid, cid, d):
        chat = self.c.execute("SELECT * FROM chats WHERE id=?", (cid,)).fetchone()
        if not chat:
            return 404, "NOT_FOUND", "会话不存在"
        if chat["type"] != "group":
            return 400, "NOT_GROUP", "只有群聊可以转让"
        if not self._is_admin(uid) and chat["owner_id"] != uid:
            return 403, "FORBIDDEN", "只有群主可以转让"
        target = int(d.get("user_id") or 0)
        if not self._is_member(cid, target):
            return 400, "NOT_MEMBER", "对方不在群里"
        self.c.execute("UPDATE chats SET owner_id=? WHERE id=?", (target, cid))
        u = self.c.execute("SELECT nickname FROM users WHERE id=?", (target,)).fetchone()
        nick = u["nickname"] if u else "成员"
        t = now()
        self.c.execute(
            "INSERT INTO messages(chat_id,sender_id,type,content,file_id,created_at) "
            "VALUES(?,?,?,?,?,?)",
            (cid, uid, "system", f"{nick} 成为新群主", "", t))
        self.c.execute("UPDATE chats SET updated_at=? WHERE id=?", (t, cid))
        self.c.commit()
        return 200, "OK", {"owner_id": target}

    def leave_chat(self, uid, cid):
        chat = self.c.execute("SELECT * FROM chats WHERE id=?", (cid,)).fetchone()
        if not chat:
            return 404, "NOT_FOUND", "会话不存在"
        if not self._is_member(cid, uid):
            return 403, "NOT_MEMBER", "不在该会话中"
        if chat["type"] == "private":
            return 400, "PRIVATE", "单聊不能退出"

        u = self.c.execute("SELECT nickname FROM users WHERE id=?", (uid,)).fetchone()
        nick = u["nickname"] if u else "成员"
        self.c.execute("DELETE FROM chat_members WHERE chat_id=? AND user_id=?", (cid, uid))

        others = self.c.execute(
            "SELECT user_id FROM chat_members WHERE chat_id=? ORDER BY joined_at ASC",
            (cid,)).fetchall()
        t = now()
        if not others:
            self.c.execute("DELETE FROM messages WHERE chat_id=?", (cid,))
            self.c.execute("DELETE FROM chats WHERE id=?", (cid,))
            self.c.commit()
            return 200, "OK", {"left": True, "deleted": True}

        if chat["owner_id"] == uid:
            new_owner = others[0]["user_id"]
            self.c.execute("UPDATE chats SET owner_id=? WHERE id=?", (new_owner, cid))
            nu = self.c.execute("SELECT nickname FROM users WHERE id=?", (new_owner,)).fetchone()
            self.c.execute(
                "INSERT INTO messages(chat_id,sender_id,type,content,file_id,created_at) "
                "VALUES(?,?,?,?,?,?)",
                (cid, new_owner, "system",
                 f"{(nu['nickname'] if nu else '成员')} 成为新群主", "", t))

        self.c.execute(
            "INSERT INTO messages(chat_id,sender_id,type,content,file_id,created_at) "
            "VALUES(?,?,?,?,?,?)",
            (cid, uid, "system", f"{nick} 退出了群聊", "", t))
        self.c.execute("UPDATE chats SET updated_at=? WHERE id=?", (t, cid))
        self.c.commit()
        return 200, "OK", {"left": True}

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

    def _banned(self, uid):
        """返回 (是否封禁, 提示)"""
        c = conn()
        r = c.execute("SELECT banned, ban_reason, ban_until FROM users WHERE id=?",
                      (uid,)).fetchone()
        c.close()
        if not r or not int(r["banned"] or 0):
            return False, ""
        reason = r["ban_reason"] or "违反社区规范"
        until = int(r["ban_until"] or 0)
        tip = f"账号已被封禁：{reason}"
        if until:
            tip += f"（解封时间 {time.strftime('%Y-%m-%d %H:%M', time.localtime(until))}）"
        return True, tip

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

        if p == "/api/notices":
            uid2 = self._auth()
            if not uid2:
                return self.err(401, "UNAUTHORIZED", "请先登录")
            api2 = Api(self)
            try:
                return self._ret(api2.notices(uid2))
            finally:
                api2.c.close()

        uid = self._auth()
        if not uid:
            return self.err(401, "UNAUTHORIZED", "请先登录")

        banned, tip = self._banned(uid)
        if banned:
            return self.err(403, "ACCOUNT_BANNED", tip)

        api = Api(self)
        try:
            if p == "/api/favorites":
                return self._ret(api.favorite_list(uid))
            if p == "/api/admin/service/chats":
                return self._ret(api.admin_service_chats(uid))
            if p == "/api/admin/chats":
                return self._ret(api.admin_chats(uid, q))
            if p == "/api/admin/reports":
                return self._ret(api.admin_reports(uid))
            m = re.fullmatch(r"/api/admin/users/(\d+)/chats", p)
            if m:
                return self._ret(api.admin_user_chats(uid, int(m.group(1))))
            if p == "/api/admin/overview":
                return self._ret(api.admin_overview(uid))
            if p == "/api/admin/users":
                return self._ret(api.admin_users(uid, q))
            m = re.fullmatch(r"/api/admin/chats/(\d+)/messages", p)
            if m:
                return self._ret(api.admin_chat_messages(uid, int(m.group(1)), q))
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

        if (p == "/api/auth/email/request" or p == "/api/auth/email/login"
                or p == "/api/auth/email/register" or p == "/api/auth/email/reset"):
            if not self._rate_ok(RATE_LIMIT_LOGIN * 2):
                return self.err(429, "TOO_MANY", "操作太频繁，请稍后再试")
            d = self._body_json()
            if d is None:
                return self.err(400, "BAD_JSON", "请求体不是合法 JSON")
            api = Api(self)
            try:
                if p.endswith("request"):
                    return self._ret(api.email_request(d))
                if p.endswith("register"):
                    return self._ret(api.email_register(d))
                if p.endswith("reset"):
                    return self._ret(api.email_reset(d))
                return self._ret(api.email_login(d))
            finally:
                api.c.close()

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

        banned, tip = self._banned(uid)
        if banned:
            return self.err(403, "ACCOUNT_BANNED", tip)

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
            if p == "/api/admin/service/reply":
                return self._ret(api.admin_service_reply(uid, d))
            if p == "/api/admin/broadcast":
                return self._ret(api.admin_broadcast(uid, d))
            if p == "/api/reports":
                return self._ret(api.report(uid, d))
            if p == "/api/admin/notices":
                return self._ret(api.admin_notice(uid, d))
            m = re.fullmatch(r"/api/admin/reports/(\d+)/resolve", p)
            if m:
                return self._ret(api.admin_resolve_report(uid, int(m.group(1)), d))
            if p == "/api/favorites":
                return self._ret(api.favorite_add(uid, d))
            m = re.fullmatch(r"/api/messages/(\d+)/recall", p)
            if m:
                return self._ret(api.recall(uid, int(m.group(1)), d))
            if p == "/api/admin/users":
                return self._ret(api.admin_create_user(uid, d))
            m = re.fullmatch(r"/api/admin/users/(\d+)/ban", p)
            if m:
                return self._ret(api.admin_ban(uid, int(m.group(1)), d))
            m = re.fullmatch(r"/api/admin/messages/(\d+)/recall", p)
            if m:
                return self._ret(api.admin_recall(uid, int(m.group(1)), d))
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
            m = re.fullmatch(r"/api/chats/(\d+)/notice", p)
            if m:
                return self._ret(api.set_notice(uid, int(m.group(1)), d))
            m = re.fullmatch(r"/api/chats/(\d+)/owner", p)
            if m:
                return self._ret(api.transfer_owner(uid, int(m.group(1)), d))
            m = re.fullmatch(r"/api/chats/(\d+)/leave", p)
            if m:
                return self._ret(api.leave_chat(uid, int(m.group(1))))
            m = re.fullmatch(r"/api/chats/(\d+)/members/(\d+)/remove", p)
            if m:
                return self._ret(api.kick_member(uid, int(m.group(1)), int(m.group(2)), d))
            if p == "/api/notices/read":
                return self._ret(api.notice_read(uid, d))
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
        banned, tip = self._banned(uid)
        if banned:
            return self.err(403, "ACCOUNT_BANNED", tip)

        m = re.fullmatch(r"/api/favorites/(\d+)", p)
        if m:
            api = Api(self)
            try:
                return self._ret(api.favorite_delete(uid, int(m.group(1))))
            finally:
                api.c.close()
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
