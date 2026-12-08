#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""压力测试：并发注册、互加好友、群发消息、并发上传"""
import json, os, sys, time, threading, urllib.request, urllib.error, random

BASE = os.environ.get("CHAT_BASE", "http://127.0.0.1:8000")
USERS = int(os.environ.get("STRESS_USERS", "12"))
MSGS = int(os.environ.get("STRESS_MSGS", "8"))

errors = []
lock = threading.Lock()


def call(method, path, body=None, token=None, raw=None, ctype="application/json"):
    data = None
    headers = {}
    if raw is not None:
        data = raw; headers["Content-Type"] = ctype
    elif body is not None:
        data = json.dumps(body).encode(); headers["Content-Type"] = "application/json"
    if token: headers["Authorization"] = "Bearer " + token
    req = urllib.request.Request(BASE + path, data=data, headers=headers, method=method)
    try:
        with urllib.request.urlopen(req, timeout=30) as r:
            return r.status, json.loads(r.read().decode())
    except urllib.error.HTTPError as e:
        try: return e.code, json.loads(e.read().decode())
        except Exception: return e.code, {}
    except Exception as e:
        return 0, {"error": str(e)}


def fail(msg):
    with lock:
        errors.append(msg)


def main():
    sfx = str(int(time.time()))[-5:]
    print(f"并发用户 {USERS}，每人群发 {MSGS} 条")

    # 1. 并发注册
    tokens, ids = {}, {}
    def reg(i):
        u = f"s{sfx}_{i}"
        s, r = None, None
        for _ in range(10):
            s, r = call("POST", "/api/auth/register",
                        {"username": u, "password": "pass1234", "nickname": f"压测{i}"})
            if s == 200 and r.get("ok"):
                break
            if s == 429:
                time.sleep(6)
                continue
            break
        if s != 200 or not r.get("ok"):
            fail(f"注册失败 {u}: {r}")
            return
        tokens[i] = r["data"]["token"]
        ids[i] = r["data"]["user"]["id"]

    t0 = time.time()
    ths = [threading.Thread(target=reg, args=(i,)) for i in range(USERS)]
    [t.start() for t in ths]; [t.join() for t in ths]
    print(f"  注册 {len(tokens)}/{USERS} 成功，用时 {time.time()-t0:.2f}s")
    if len(tokens) < USERS:
        print("部分注册失败，终止"); print(errors[:3]); sys.exit(1)

    # 2. 建一个大群
    s, r = call("POST", "/api/chats/group",
                {"title": f"压测群{sfx}", "member_ids": [ids[i] for i in range(1, USERS)]},
                token=tokens[0])
    if s != 200:
        fail(f"建群失败: {r}"); print(errors); sys.exit(1)
    gid = r["data"]["id"]
    print(f"  群 id={gid}，成员 {len(r['data']['members'])}")

    # 3. 并发群发
    t0 = time.time()
    def send(i):
        for k in range(MSGS):
            s, r = call("POST", f"/api/chats/{gid}/messages",
                        {"type": "text", "content": f"用户{i} 第{k}条 😀"}, token=tokens[i])
            if s != 200:
                fail(f"发消息失败 u{i}#{k}: {r}")

    ths = [threading.Thread(target=send, args=(i,)) for i in range(USERS)]
    [t.start() for t in ths]; [t.join() for t in ths]
    cost = time.time() - t0
    total = USERS * MSGS
    print(f"  发送 {total} 条，用时 {cost:.2f}s，约 {total/cost:.0f} 条/秒")

    # 4. 并发拉取
    def fetch(i):
        s, r = call("GET", f"/api/chats/{gid}/messages?limit=200", token=tokens[i])
        if s != 200:
            fail(f"拉消息失败 u{i}: {r}")
        elif len(r["data"]) < total:
            fail(f"消息数不足 u{i}: {len(r['data'])} < {total}")

    ths = [threading.Thread(target=fetch, args=(i,)) for i in range(USERS)]
    [t.start() for t in ths]; [t.join() for t in ths]

    # 5. 并发上传
    png = bytes.fromhex(
        "89504e470d0a1a0a0000000d49484452000000010000000108060000001f15c4"
        "890000000d4944415478da63f8ffff3f0005fe02fea735a1e50000000049454e"
        "44ae426082")
    def up(i):
        s, r = call("POST", f"/api/upload?name=p{i}.png&mime=image/png",
                    raw=png, token=tokens[i], ctype="image/png")
        if s != 200:
            fail(f"上传失败 u{i}: {r}")

    ths = [threading.Thread(target=up, args=(i,)) for i in range(USERS)]
    [t.start() for t in ths]; [t.join() for t in ths]

    # 6. 校验总数
    s, r = call("GET", f"/api/chats/{gid}/messages?limit=500", token=tokens[0])
    got = len(r.get("data", []))
    print(f"  最终消息数 {got}（含 1 条系统消息，期望 {total+1}）")
    if got != total + 1:
        fail(f"消息总数不符: {got}")

    print(f"\n错误数: {len(errors)}")
    for e in errors[:5]:
        print("  -", e)
    if errors:
        sys.exit(1)
    print("压力测试通过 ✅")


if __name__ == "__main__":
    main()
