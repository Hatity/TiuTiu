#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""端到端接口自测：注册 / 登录 / 好友 / 单聊 / 群聊 / 文件 / 增量"""
import json
import os
import sys
import urllib.request
import urllib.error

BASE = os.environ.get("CHAT_BASE", "http://127.0.0.1:8000")
FAILS = []
STEPS = 0


def call(method, path, body=None, token=None, raw=None, ctype="application/json"):
    url = BASE + path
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
    req = urllib.request.Request(url, data=data, headers=headers, method=method)
    try:
        with urllib.request.urlopen(req, timeout=20) as r:
            return r.status, json.loads(r.read().decode())
    except urllib.error.HTTPError as e:
        return e.code, json.loads(e.read().decode())



def register_retry(username, nickname="测试"):
    """遇到限流时退避重试"""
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
    global STEPS
    STEPS += 1
    if cond:
        print(f"  ✓ {name}")
    else:
        print(f"  ✗ {name}  {extra}")
        FAILS.append(name)


def step(title):
    print(f"\n[{title}]")


def main():
    print(f"目标: {BASE}")

    step("健康检查")
    s, r = call("GET", "/api/health")
    check("health 200", s == 200 and r["data"]["status"] == "up", r)

    import time
    suffix = str(int(time.time()))[-6:]
    u1, u2 = f"alice{suffix}", f"bob{suffix}"

    step("注册")
    s, r = register_retry(u1, "爱丽丝")
    check("注册 A", s == 200 and r["ok"], r)
    t1 = r["data"]["token"]; id1 = r["data"]["user"]["id"]

    s, r = register_retry(u2, "鲍勃")
    check("注册 B", s == 200 and r["ok"], r)
    t2 = r["data"]["token"]; id2 = r["data"]["user"]["id"]

    s, r = call("POST", "/api/auth/register", {"username": u1, "password": "pass1234"})
    check("重复注册被拒", s == 400 and r["error"] == "USERNAME_TAKEN", r)

    step("登录")
    s, r = call("POST", "/api/auth/login", {"username": u1, "password": "pass1234"})
    check("登录 A", s == 200 and r["ok"], r)
    t1 = r["data"]["token"]
    s, r = call("POST", "/api/auth/login", {"username": u1, "password": "wrong"})
    check("错误密码被拒", s == 401, r)

    step("资料")
    s, r = call("GET", "/api/me", token=t1)
    check("me 返回昵称", s == 200 and r["data"]["nickname"] == "爱丽丝", r)

    step("搜索与好友")
    s, r = call("GET", f"/api/users/search?q={u2}", token=t1)
    check("搜索到 B", s == 200 and any(x["username"] == u2 for x in r["data"]), r)

    s, r = call("POST", "/api/friends/request", {"user_id": id2, "note": "你好"}, token=t1)
    check("A 申请 B", s == 200, r)

    s, r = call("GET", "/api/friends/requests", token=t2)
    check("B 收到申请", s == 200 and len(r["data"]) >= 1, r)
    rid = r["data"][0]["id"]

    s, r = call("POST", "/api/friends/respond", {"request_id": rid, "accept": True}, token=t2)
    check("B 同意", s == 200, r)

    s, r = call("GET", "/api/friends", token=t1)
    check("A 好友含 B", s == 200 and any(x["id"] == id2 for x in r["data"]), r)

    step("单聊")
    s, r = call("POST", "/api/chats/private", {"user_id": id2}, token=t1)
    check("创建单聊", s == 200 and r["data"]["type"] == "private", r)
    cid = r["data"]["id"]

    s, r = call("POST", f"/api/chats/{cid}/messages", {"type": "text", "content": "你好呀 👋"}, token=t1)
    check("发文本", s == 200 and r["data"]["type"] == "text", r)
    mid = r["data"]["id"]

    s, r = call("GET", f"/api/chats/{cid}/messages", token=t2)
    check("B 能拉到消息", s == 200 and any(m["id"] == mid for m in r["data"]), r)

    s, r = call("POST", f"/api/chats/{cid}/messages", {"type": "text", "content": "  "}, token=t1)
    check("空消息被拒", s == 400, r)

    step("文件 / 图片")
    png = bytes.fromhex(
        "89504e470d0a1a0a0000000d49484452000000010000000108060000001f15c4"
        "890000000d4944415478da63f8ffff3f0005fe02fea735a1e50000000049454e"
        "44ae426082")
    s, r = call("POST", "/api/upload?name=test.png&mime=image/png", raw=png, token=t1,
                ctype="image/png")
    check("上传图片", s == 200 and r["data"]["size"] == len(png), r)
    fid = r["data"]["id"]

    s, r = call("POST", f"/api/chats/{cid}/messages",
                {"type": "image", "file_id": fid, "content": ""}, token=t1)
    check("发送图片消息", s == 200 and r["data"]["file_id"] == fid, r)

    data = urllib.request.urlopen(BASE + f"/api/files/{fid}", timeout=20).read()
    check("下载文件一致", data == png, f"{len(data)} bytes")

    step("群聊")
    s, r = call("POST", "/api/chats/group", {"title": "测试群", "member_ids": [id2]}, token=t1)
    check("建群", s == 200 and r["data"]["type"] == "group", r)
    gid = r["data"]["id"]
    check("群名正确", r["data"]["title"] == "测试群")
    check("群成员 2 人", len(r["data"]["members"]) == 2, r)

    s, r = call("POST", f"/api/chats/{gid}/messages", {"type": "text", "content": "群消息"}, token=t2)
    check("B 在群里发言", s == 200, r)

    s, r = call("GET", "/api/chats", token=t2)
    check("B 会话列表含群", s == 200 and any(c["id"] == gid for c in r["data"]), r)

    step("增量")
    s, r = call("GET", "/api/updates?cursor=0", token=t2)
    check("updates 有数据", s == 200 and len(r["data"]["messages"]) > 0, r)
    cur = r["data"]["cursor"]
    s, r = call("GET", f"/api/updates?cursor={cur}", token=t2)
    check("updates 游标递增为空", s == 200 and len(r["data"]["messages"]) == 0, r)

    step("权限")
    s, r = call("GET", f"/api/chats/{cid}/messages", token=None)
    check("无 token 401", s == 401, r)

    s, r = call("GET", "/api/nothing", token=t1)
    check("未知接口 404", s == 404, r)

    print(f"\n共 {STEPS} 项，失败 {len(FAILS)}")
    if FAILS:
        print("失败项: " + ", ".join(FAILS))
        sys.exit(1)
    print("全部通过 ✅")


if __name__ == "__main__":
    main()
