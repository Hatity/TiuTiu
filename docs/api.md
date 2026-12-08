# 接口说明

所有接口基于 HTTPS，响应体统一为 JSON：

```json
{"ok": true,  "data": ...}
{"ok": false, "error": "CODE", "message": "可读说明"}
```

登录后需要携带：

```
Authorization: Bearer <token>
```

`token` 为 64 位十六进制字符串，有效期 90 天；登出后立即失效。

---

## 认证

### POST `/api/auth/register`

```json
{"username": "demo", "password": "pass1234", "nickname": "演示"}
```

约束：`username` 3–32 位字母数字下划线；`password` ≥ 6 位；`nickname` ≤ 24 字。

返回：`token` 与 `user`。

### POST `/api/auth/login`

```json
{"username": "demo", "password": "pass1234"}
```

错误：`401 BAD_CREDENTIALS`。

限流：登录每 IP 15 次/分钟，注册每 IP 20 次/分钟，超出返回 `429 TOO_MANY`。

### POST `/api/auth/logout`

使当前 token 失效。

### GET `/api/me`

返回当前用户，附 `friends`（好友数）与 `chats`（会话数）。

### POST `/api/me`

修改昵称或头像：

```json
{"nickname": "新昵称", "avatar": "/api/files/xxx"}
```

---

## 用户与好友

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/users/search?q=` | 按用户名或昵称搜索，返回数组，元素含 `is_friend` |
| GET | `/api/friends` | 好友数组 |
| POST | `/api/friends/request` | `{"user_id": 2, "note": "hi"}` |
| GET | `/api/friends/requests` | 收到的待处理申请 |
| POST | `/api/friends/respond` | `{"request_id": 1, "accept": true}` |
| DELETE | `/api/friends/{id}` | 删除好友（双向生效） |

说明：

- 对方已向你发出待处理申请时，你再申请会自动互相成为好友，返回 `auto_accepted: true`。
- 重复申请返回 `400 DUPLICATE`。

---

## 会话

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/chats` | 会话数组，按 `updated_at` 倒序，含 `members` 与 `last` |
| POST | `/api/chats/private` | `{"user_id": 2}`，已存在则复用 |
| POST | `/api/chats/group` | `{"title": "群名", "member_ids": [2, 3]}` |
| POST | `/api/chats/{id}/members` | `{"user_ids": [4]}` |
| GET | `/api/chats/{id}` | 会话详情（含成员） |

会话对象：

```json
{
  "id": 3,
  "type": "private",
  "title": "对方的昵称",
  "owner_id": 1,
  "updated_at": 1796707809,
  "members": [{"id": 1, "username": "demo", "nickname": "演示", "avatar": ""}],
  "last": {"id": 12, "chat_id": 3, "sender_id": 1, "type": "text",
           "content": "你好", "file_id": "", "created_at": 1796707809}
}
```

---

## 消息

### GET `/api/chats/{id}/messages`

参数：

| 参数 | 说明 |
|---|---|
| `after_id` | 拉取 id 大于该值的消息（增量 / 轮询） |
| `before_id` | 拉取 id 小于该值的消息（翻历史） |
| `limit` | 默认 50，最大 200 |

返回按 id 升序的数组。

### POST `/api/chats/{id}/messages`

```json
{"type": "text", "content": "你好"}
{"type": "image",   "file_id": "a1b2c3"}
{"type": "sticker", "file_id": "d4e5f6"}
{"type": "file",    "content": "报告.pdf", "file_id": "g7h8i9"}
```

`type` 取值：`text` / `image` / `sticker` / `file`。文本上限 4000 字；
非文本类型必须带 `file_id`。

错误：`403 NOT_MEMBER`（会话成员校验）、`404 FILE_NOT_FOUND`、`400 BAD_TYPE`。

---

## 文件

### POST `/api/upload?name=&mime=`

请求体为文件原始字节（不是 multipart），`Content-Type` 为文件类型。

```bash
curl -X POST "https://host/api/upload?name=a.png&mime=image/png" \
     -H "Authorization: Bearer $TOKEN" \
     --data-binary @a.png
```

返回：

```json
{"id": "a1b2c3", "name": "a.png", "mime": "image/png",
 "size": 1234, "url": "/api/files/a1b2c3"}
```

上限 32 MB（服务端 `MAX_BODY`），超过返回 `413 TOO_LARGE`。
nginx 侧需放宽 `client_max_body_size`，否则请求在 nginx 就被拦截。

### GET `/api/files/{id}`

直接返回文件字节，带 `Content-Disposition` 与 `Cache-Control`。

---

## 增量

### GET `/api/updates?cursor=`

返回：

```json
{"messages": [...], "cursor": 128, "pending_requests": 1}
```

`messages` 为我所在会话中 id 大于 `cursor` 的消息，按 id 升序。
`pending_requests` 为待处理好友申请数，可用于红点提示。

---

## 健康检查

### GET `/api/health`

```json
{"status": "up", "time": 1796707809}
```

支持 `GET` 与 `HEAD`，可用于探活。

---

## 错误码

| 错误 | HTTP | 说明 |
|---|---|---|
| `UNAUTHORIZED` | 401 | 未登录或 token 失效 |
| `BAD_CREDENTIALS` | 401 | 用户名或密码错误 |
| `USERNAME_TAKEN` | 400 | 用户名被占用 |
| `BAD_USERNAME` / `BAD_PASSWORD` | 400 | 格式不符 |
| `DUPLICATE` | 400 | 重复的好友申请 |
| `NOT_MEMBER` | 403 | 不在该会话中 |
| `NOT_FOUND` | 404 | 资源不存在 |
| `TOO_LARGE` | 413 | 请求体超限 |
| `TOO_MANY` | 429 | 触发限流 |
| `BAD_JSON` | 400 | 请求体不是合法 JSON |
