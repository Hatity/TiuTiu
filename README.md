# TiuTiu

即时通讯客户端与服务端。

Android 客户端使用原生 Java 与系统框架实现（无 AndroidX、无第三方 SDK），
服务端是单文件 Python 程序，使用 SQLite 存储，不依赖任何 Web 框架。
支持单聊、群聊、好友、文本、Emoji、表情包、图片与文件传输。

```
术语：昵称 = 登录名（唯一）；TiuTiu号 = 数字编号；密码 = 登录密码

官网 / 下载    https://tt.natity.org/
服务端接口     https://tt.natity.org/api
当前版本       4.4.1
```

---

## 功能

### 客户端

| 模块 | 说明 |
|---|---|
| 账号 | 只有四样：头像、名字、TiuTiu号、密码 |
| 登录 | 名字或 TiuTiu号 + 密码 |
| 登录 | 昵称或 TiuTiu号 + 密码 |
| 好友 | 搜索、申请、同意、拒绝、双向删除 |
| 单聊 | 会话自动复用；文本、Emoji、图片、表情包、文件 |
| 群聊 | 建群、拉人、群公告（可折叠）、成员列表、群主转让、退群 |
| 消息 | 复制 / 转发 / 收藏 / 删除 / 撤回（2 分钟内）；举报 |
| 文件 | 单文件 ≤ 32 MB，服务端统一存储 |
| 通知 | 新消息会出现在系统通知栏，点击直接进会话；只保留消息提示音 |
| 主题 | 深色主题（对齐 QQ 暗色），矢量图标，无位图依赖 |
| 其他 | 首次引导页、离线帮助中心、设置（提示音 / 字体大小 / 清缓存） |

### 官方机制

```
TiuTiu服务      官方服务号，关键词自动回复（注册/登录/密码/禁言/文件/举报）
TiuTiu 用户群   官方群，新用户注册后自动加入，进群发欢迎消息
官方标签        管理员与官方号在列表、聊天、群成员里显示「官方」蓝标
```

### 管理端（独立 APK，包名 org.natity.chat.admin）

```
用户管理   建号、搜索、删除、封禁（自定义天数）、禁言（自定义原因与时长）
群聊/私聊  查看所有会话与消息，长按撤回（审核不通过）
举报       待审列表，一键撤回并处理
服务       官方服务号会话，可直接以服务号身份回复、群发公告
群成员     查看成员、移出成员
```

---

## 目录结构

```
android/                 Android 客户端
  AndroidManifest.xml
  src/org/natity/chat/   业务代码
  res/                   图标、主题、矢量图标
  assets/                引导图、表情、音效、帮助页

server/                  服务端
  server.py              单文件服务端（标准库 + SQLite）
  selftest.py            接口自测
  selftest2.py           边界测试
  contract_test.py       客户端契约测试
  stresstest.py          并发压测

docs/
  api.md                 接口说明
  deploy.md              部署说明

web/                     官方下载站页面
build.ps1                完整包构建（含全部素材）
build-lite.ps1           精简包构建（14 MB，正式分发用）
build-admin.ps1          管理端构建
```

---

## 构建

依赖：

```
JDK 22
Android SDK build-tools 35.0.0
platforms;android-34
```

```powershell
# 正式版（14 MB）
powershell -ExecutionPolicy Bypass -File build-lite.ps1

# 完整素材版（111 MB）
powershell -ExecutionPolicy Bypass -File build.ps1

# 管理端
powershell -ExecutionPolicy Bypass -File build-admin.ps1
```

产物：

```
build-lite\TiuTiu-lite.apk     正式版
build\TiuTiu.apk               完整素材版
build-admin\TiuTiuAdmin.apk    管理端
```

签名密钥位于 `keys/tiutiu.jks`，**不要提交到仓库**（已在 .gitignore 排除）。

---

## 服务端

```bash
cd server
CHAT_HOST=127.0.0.1 CHAT_PORT=8000 python3 server.py
```

首次启动自动建表，数据落在同目录：

```
chat.db      SQLite 数据库
files/       上传的文件
```

健康检查：

```bash
curl http://127.0.0.1:8000/api/health
```

部署细节见 [docs/deploy.md](docs/deploy.md)。

---

## 接口

统一响应：

```json
{"ok": true, "data": ...}
{"ok": false, "error": "CODE", "message": "说明"}
```

登录后携带 `Authorization: Bearer <token>`。

主要接口见 [docs/api.md](docs/api.md)，核心包括：

```
POST /api/auth/register|login|logout
GET  /api/me                      POST /api/me
GET  /api/users/search            GET  /api/friends
POST /api/friends/request|respond GET  /api/friends/requests
GET  /api/chats                   POST /api/chats/private|group
GET  /api/chats/{id}              GET  /api/chats/{id}/messages
POST /api/chats/{id}/messages     POST /api/chats/{id}/notice
POST /api/chats/{id}/owner        POST /api/chats/{id}/leave
POST /api/messages/{id}/recall    POST /api/reports
GET  /api/favorites               POST /api/favorites
POST /api/upload                  GET  /api/files/{id}
GET  /api/updates                 GET  /api/health
```

管理接口（需 admin）：

```
GET  /api/admin/overview          GET  /api/admin/users
POST /api/admin/users             POST /api/admin/users/{id}/ban
GET  /api/admin/chats             GET  /api/admin/chats/{id}/messages
POST /api/admin/messages/{id}/recall
GET  /api/admin/reports           POST /api/admin/reports/{id}/resolve
GET  /api/admin/service/chats     POST /api/admin/service/reply
POST /api/admin/broadcast
```

---

## 测试

```powershell
powershell -ExecutionPolicy Bypass -File run-tests.ps1
```

```
server/selftest.py        28 项   注册登录 / 好友 / 单聊 / 群聊 / 文件 / 增量
server/selftest2.py       22 项   重复申请 / 非成员 / 非法类型 / 分页 / 登出
server/contract_test.py   43 项   服务端字段与客户端解析逐项比对
test/ModelsTest.java      35 项   用真实响应 fixture 验证解析
server/stresstest.py      —       12 用户并发 96 条消息，校验总数与错误数
```

---

## 说明

- 客户端不读取通讯录、短信、通话记录，不含广告与统计 SDK。
- 服务端仅使用 Python 标准库与 SQLite，数据不经过第三方平台。
- 本项目用于自建通讯服务与学习交流，请勿用于未经授权的用途。

## 许可

MIT License，见 [LICENSE](LICENSE)。
