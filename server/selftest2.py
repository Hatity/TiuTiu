#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""第二阶段测试：边界与异常路径"""
import json, os, sys, time, urllib.request, urllib.error

BASE = os.environ.get("CHAT_BASE", "http://127.0.0.1:8000")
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
        with urllib.request.urlopen(req, timeout=20) as r:
            return r.status, json.loads(r.read().decode())
    except urllib.error.HTTPError as e:
        try:
            return e.code, json.loads(e.read().decode())
        except Exception:
            return e.code, {}



def register_retry(username, nickname="测试"):
    import time as _t
    for _ in range(8):
        s, r = call("POST", "/api/auth/register",
                    {"username": username, "password": "pass1234", "nickname": nickname})
        if s == 200:
            return s, r
        if s == 429:
            _t.sleep(8)
            continue
        return s, r
    return s, r

def check(name, cond, extra=""):
    global N
    N += 1
    print(("  ✓ " if cond else "  ✗ ") + name + ("" if cond else f"  {extra}"))
    if not cond:
        FAILS.append(name)


def sec(t):
    print(f"\n[{t}]")


def main():
    sfx = str(int(time.time()))[-6:]
    a, b, c = f"e1{sfx}", f"e2{sfx}", f"e3{sfx}"

    sec("准备账号")
    _, r = register_retry(a, "甲")
    ta, ia = r["data"]["token"], r["data"]["user"]["id"]
    _, r = register_retry(b, "乙")
    tb, ib = r["data"]["token"], r["data"]["user"]["id"]
    _, r = register_retry(c, "丙")
    tc, ic = r["data"]["token"], r["data"]["user"]["id"]
    check("三个账号就绪", bool(ta and tb and tc))

    sec("好友申请边界")
    s, r = call("POST", "/api/friends/request", {"user_id": ib}, token=ta)
    check("A→B 申请", s == 200, r)
    s, r = call("POST", "/api/friends/request", {"user_id": ib}, token=ta)
    check("重复申请被拒", s == 400 and r.get("error") == "DUPLICATE", r)
    s, r = call("POST", "/api/friends/request", {"user_id": ia}, token=tb)
    check("反向申请自动成为好友", s == 200 and r["data"]["auto_accepted"], r)
    s, r = call("GET", "/api/friends", token=ta)
    check("A 好友含 B", any(x["id"] == ib for x in r["data"]), r)

    sec("群聊权限")
    s, r = call("POST", "/api/chats/group", {"title": "边界群", "member_ids": [ib]}, token=ta)
    gid = r["data"]["id"]
    check("建群成功", s == 200 and len(r["data"]["members"]) == 2, r)

    s, r = call("GET", f"/api/chats/{gid}/messages", token=tc)
    check("非成员拉消息 403", s == 403, r)
    s, r = call("POST", f"/api/chats/{gid}/messages", {"type": "text", "content": "x"}, token=tc)
    check("非成员发言 403", s == 403, r)

    s, r = call("POST", f"/api/chats/{gid}/members", {"user_ids": [ic]}, token=ta)
    check("拉丙进群", s == 200 and len(r["data"]["members"]) == 3, r)
    s, r = call("POST", f"/api/chats/{gid}/messages", {"type": "text", "content": "欢迎"}, token=tc)
    check("丙进群后可发言", s == 200, r)

    sec("消息边界")
    s, r = call("POST", f"/api/chats/{gid}/messages", {"type": "image", "file_id": "deadbeef"}, token=ta)
    check("不存在的文件被拒", s == 404, r)
    s, r = call("POST", f"/api/chats/{gid}/messages", {"type": "video", "content": "x"}, token=ta)
    check("非法类型被拒", s == 400, r)
    s, r = call("POST", f"/api/chats/{gid}/messages",
                {"type": "text", "content": "😀 emoji 测试 🎉 中文"}, token=ta)
    check("emoji + 中文可发送", s == 200, r)
    mid = r["data"]["id"]
    s, r = call("GET", f"/api/chats/{gid}/messages?limit=1", token=ta)
    check("limit=1 生效", s == 200 and len(r["data"]) == 1, r)
    check("中文内容一致", r["data"][0]["content"] == "😀 emoji 测试 🎉 中文", r["data"][0])

    sec("资料更新")
    s, r = call("POST", "/api/me", {"nickname": "甲改名"}, token=ta)
    check("改昵称", s == 200 and r["data"]["nickname"] == "甲改名", r)
    s, r = call("GET", f"/api/chats/{gid}", token=ta)
    check("群详情里昵称同步", r["data"]["members"][0]["nickname"] == "甲改名" or
          any(m["nickname"] == "甲改名" for m in r["data"]["members"]), r)

    sec("登出")
    s, r = call("POST", "/api/auth/logout", {}, token=tc)
    check("登出成功", s == 200, r)
    s, r = call("GET", "/api/me", token=tc)
    check("登出后 token 失效", s == 401, r)

    sec("好友删除")
    s, r = call("DELETE", f"/api/friends/{ib}", token=ta)
    check("删除好友", s == 200, r)
    s, r = call("GET", "/api/friends", token=ta)
    check("好友列表已更新", not any(x["id"] == ib for x in r["data"]), r)

    sec("搜索")
    s, r = call("GET", "/api/users/search?q=" + "zzzzzz", token=ta)
    check("搜不到返回空数组", s == 200 and r["data"] == [], r)

    print(f"\n共 {N} 项，失败 {len(FAILS)}")
    if FAILS:
        print("失败: " + ", ".join(FAILS))
        sys.exit(1)
    print("全部通过 ✅")


if __name__ == "__main__":
    main()
