#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""客户端契约测试

目的：验证服务端返回的 JSON 结构，与 Android 客户端解析代码读取的字段
      完全一致（字段名、类型、数组/对象形态、可空性）。

覆盖客户端会解析的每一处：
  Models.User.parse        id username nickname avatar is_friend
  Models.Chat.parse        id type title owner_id updated_at members[] last{}
  Models.Msg.parse         id chat_id sender_id type content file_id created_at
  Models.Req.parse         id from{} note
  Api.chats                -> data 是数组
  Api.messages             -> data 是数组
  Api.privateChat          -> data 是对象
  Api.groupChat            -> data 是对象（含 members）
  Api.upload               -> data.id / name / size / url
  Api.updates              -> data.messages[] / cursor / pending_requests
"""
import json, os, sys, time, urllib.request, urllib.error

BASE = os.environ.get("CHAT_BASE", "https://natity.org")
FAILS = []
N = 0


def call(method, path, body=None, token=None, raw=None, ctype="application/json"):
    data = None
    headers = {}
    if raw is not None:
        data = raw
        headers["Content-Type"] = ctype
    elif body is not None:
        data = json.dumps(body).encode()
        headers["Content-Type"] = "application/json"
    if token:
        headers["Authorization"] = "Bearer " + token
    req = urllib.request.Request(BASE + path, data=data, headers=headers, method=method)
    try:
        with urllib.request.urlopen(req, timeout=30) as r:
            return r.status, json.loads(r.read().decode())
    except urllib.error.HTTPError as e:
        try:
            return e.code, json.loads(e.read().decode())
        except Exception:
            return e.code, {}



def register_retry(username, nickname="测试"):
    for _ in range(8):
        s, r = call("POST", "/api/auth/register",
                    {"username": username, "password": "pass1234", "nickname": nickname})
        if s == 200:
            return s, r
        if s == 429:
            time.sleep(8)
            continue
        return s, r
    return s, r

def check(name, cond, extra=""):
    global N
    N += 1
    print(("  ✓ " if cond else "  ✗ ") + name + ("" if cond else f"  → {extra}"))
    if not cond:
        FAILS.append(name)


def is_int(v):
    return isinstance(v, int) and not isinstance(v, bool)


def has(obj, key, types=None, nullable=False):
    if key not in obj:
        return False, f"缺字段 {key}"
    v = obj[key]
    if v is None:
        return nullable, f"{key} 为 null"
    if types and not isinstance(v, types):
        return False, f"{key} 类型 {type(v).__name__} 不是 {types}"
    return True, ""


def check_user(u, label):
    ok = True
    for k, t in [("id", int), ("username", str), ("nickname", str), ("avatar", str)]:
        good, why = has(u, k, t)
        if not good:
            check(f"{label}.{k}", False, why)
            ok = False
    if ok:
        check(f"{label} 用户结构", True)


def check_msg(m, label):
    ok = True
    for k, t in [("id", int), ("chat_id", int), ("sender_id", int),
                 ("type", str), ("content", str), ("file_id", str), ("created_at", int)]:
        good, why = has(m, k, t)
        if not good:
            check(f"{label}.{k}", False, why)
            ok = False
    if ok:
        check(f"{label} 消息结构", True)


def main():
    sfx = str(int(time.time()))[-6:]
    a, b = f"c1{sfx}", f"c2{sfx}"

    print(f"\n[注册 / 登录]")
    s, r = register_retry(a, "契约甲")
    check("register 返回 ok", s == 200 and r.get("ok"), r)
    tok_a = r["data"]["token"]
    check("data.token 是 64 位十六进制", isinstance(tok_a, str) and len(tok_a) == 64 and
          all(c in "0123456789abcdef" for c in tok_a), f"len={len(tok_a)}")
    check_user(r["data"]["user"], "register.user")
    ida = r["data"]["user"]["id"]

    s, r = register_retry(b, "契约乙")
    tok_b = r["data"]["token"]
    idb = r["data"]["user"]["id"]

    s, r = call("POST", "/api/auth/register", {"username": a, "password": "pass1234"})
    check("错误结构含 error/message", r.get("ok") is False and "error" in r and "message" in r, r)

    print("\n[me]")
    s, r = call("GET", "/api/me", token=tok_a)
    check_user(r["data"], "me")
    check("me.friends 是整数", is_int(r["data"].get("friends")), r["data"].get("friends"))
    check("me.chats 是整数", is_int(r["data"].get("chats")), r["data"].get("chats"))

    print("\n[搜索 / 好友]")
    s, r = call("GET", f"/api/users/search?q={b}", token=tok_a)
    check("search 返回数组", isinstance(r["data"], list), type(r["data"]))
    u = next((x for x in r["data"] if x["username"] == b), None)
    check("搜索结果含目标用户", u is not None)
    check("搜索结果含 is_friend 布尔", isinstance(u.get("is_friend"), bool), u.get("is_friend"))

    s, r = call("POST", "/api/friends/request", {"user_id": idb, "note": "hi"}, token=tok_a)
    check("申请返回 auto_accepted 布尔", isinstance(r["data"].get("auto_accepted"), bool), r)

    s, r = call("GET", "/api/friends/requests", token=tok_b)
    check("申请列表是数组", isinstance(r["data"], list))
    req = r["data"][0]
    check("申请 id 是整数", is_int(req.get("id")))
    check_user(req.get("from") or {}, "request.from")
    check("申请 note 是字符串", isinstance(req.get("note"), str))

    s, r = call("POST", "/api/friends/respond", {"request_id": req["id"], "accept": True}, token=tok_b)
    check("同意返回 accepted 布尔", isinstance(r["data"].get("accepted"), bool), r)

    s, r = call("GET", "/api/friends", token=tok_a)
    check("好友列表是数组", isinstance(r["data"], list), type(r["data"]))
    check_user(r["data"][0], "friend")

    print("\n[单聊]")
    s, r = call("POST", "/api/chats/private", {"user_id": idb}, token=tok_a)
    c1 = r["data"]
    for k, t in [("id", int), ("type", str), ("title", str), ("owner_id", int), ("updated_at", int)]:
        good, why = has(c1, k, t)
        check(f"chat.{k}", good, why)
    check("chat.type == private", c1.get("type") == "private", c1.get("type"))
    check("chat.members 是数组", isinstance(c1.get("members"), list))
    check("chat.last 可为 null", c1.get("last") is None or isinstance(c1.get("last"), dict))
    check_user(c1["members"][0], "chat.member")
    cid = c1["id"]

    s, r = call("POST", f"/api/chats/{cid}/messages", {"type": "text", "content": "契约测试 😀"}, token=tok_a)
    check_msg(r["data"], "sent")

    s, r = call("GET", f"/api/chats/{cid}/messages", token=tok_b)
    check("messages 返回数组", isinstance(r["data"], list), type(r["data"]))
    check_msg(r["data"][0], "fetched")

    print("\n[群聊]")
    s, r = call("POST", "/api/chats/group", {"title": "契约群", "member_ids": [idb]}, token=tok_a)
    g = r["data"]
    check("group.type == group", g.get("type") == "group", g.get("type"))
    check("group.title 正确", g.get("title") == "契约群", g.get("title"))
    check("group 成员 2 人", len(g.get("members", [])) == 2, len(g.get("members", [])))
    gid = g["id"]

    print("\n[上传 / 图片消息]")
    png = bytes.fromhex(
        "89504e470d0a1a0a0000000d49484452000000010000000108060000001f15c4"
        "890000000d4944415478da63f8ffff3f0005fe02fea735a1e50000000049454e"
        "44ae426082")
    s, r = call("POST", "/api/upload?name=%E5%A5%91%E7%BA%A6.png&mime=image/png",
                raw=png, token=tok_a, ctype="image/png")
    up = r["data"]
    check("upload.id 是字符串", isinstance(up.get("id"), str), up.get("id"))
    check("upload.name 保留中文", up.get("name") == "契约.png", up.get("name"))
    check("upload.size 与字节数一致", up.get("size") == len(png), up.get("size"))
    check("upload.url 形如 /api/files/x", str(up.get("url", "")).startswith("/api/files/"), up.get("url"))

    s, r = call("POST", f"/api/chats/{cid}/messages",
                {"type": "image", "file_id": up["id"]}, token=tok_a)
    check("图片消息 file_id 回显", r["data"].get("file_id") == up["id"], r["data"])

    print("\n[列表形态]")
    s, r = call("GET", "/api/chats", token=tok_a)
    check("chats 返回数组", isinstance(r["data"], list), type(r["data"]))
    check("chats 元素含 last", all("last" in c for c in r["data"]))

    s, r = call("GET", "/api/updates?cursor=0", token=tok_a)
    check("updates.messages 是数组", isinstance(r["data"].get("messages"), list))
    check("updates.cursor 是整数", is_int(r["data"].get("cursor")))
    check("updates.pending_requests 是整数", is_int(r["data"].get("pending_requests")))

    print(f"\n共 {N} 项，失败 {len(FAILS)}")
    if FAILS:
        print("失败: " + ", ".join(FAILS))
        sys.exit(1)
    print("客户端契约全部匹配 ✅")


if __name__ == "__main__":
    main()
