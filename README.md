# TiuTiu

轻量级即时通讯客户端与服务端。

Android 客户端使用原生 Java 与系统框架实现（无 AndroidX、无第三方 SDK），
安装包约 81 KB；服务端是单文件 Python 程序，使用 SQLite 存储，不依赖任何
Web 框架。支持单聊、群聊、好友、文本、Emoji、表情包、图片与文件传输。

```
官网 / 下载    https://tt.natity.org/
服务端         https://natity.org/api   （当前主域 DNS 维护中，可用 tt.natity.org/api）
```

---

## 目录结构

```
android/                 Android 客户端
  AndroidManifest.xml
  src/org/natity/chat/   业务代码（Activity / 适配器 / 网络层 / 数据模型）
  res/                   图标与主题
  assets/stickers/       内置表情包素材

server/                  服务端
  server.py              单文件服务端（标准库 + SQLite）
  selftest.py            接口自测
  selftest2.py           边界测试
  contract_test.py       客户端契约测试
  stresstest.py          并发压测

test/                    客户端解析层单元测试
  ModelsTest.java
  stubs/                 运行测试用的 android.os 空实现

docs/                    文档
  api.md                 接口说明
  deploy.md              部署说明

web/                     官方下载站页面
build.ps1                无 Gradle 的 APK 构建脚本
run-tests.ps1            一键运行全部测试
```

---

## 功能

| 模块 | 说明 |
|---|---|
| 账号 | 注册、登录、登出；密码 PBKDF2-SHA256 加盐存储；token 有效期 90 天 |
| 好友 | 搜索用户、发起申请、同意 / 拒绝、删除（双向）；互相申请自动成为好友 |
| 单聊 | 会话自动复用；文本、Emoji、图片、表情包、文件 |
| 群聊 | 创建群、拉人进群、群消息显示发送者昵称、系统消息 |
| 消息 | 文本（≤ 4000 字）、图片、表情包、文件；游标分页；轮询增量拉取 |
| 文件 | 单文件 ≤ 32 MB，服务端统一存储，客户端可保存到系统下载目录 |
| 客户端 | 会话列表 4 秒轮询、聊天窗口 2 秒轮询、token 失效自动回登录页 |

---

## 快速开始

### 服务端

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

### 客户端

需要 JDK 17+ 与 Android SDK（build-tools 35、platform android-34）：

```powershell
powershell -ExecutionPolicy Bypass -File build.ps1
# 产物：build\TiuTiu.apk
```

签名密钥位于 `keys/tiutiu.jks`，**不要提交到仓库**（已在 .gitignore 中排除）。

客户端服务器地址在 `android/src/org/natity/chat/Api.java`：

```java
public static String BASE = "https://natity.org";
```

也可以在 App 的「编辑资料 → 服务器地址」里改，改完需要重新登录。

---

## 接口

响应统一为：

```json
{"ok": true, "data": ...}
{"ok": false, "error": "CODE", "message": "说明"}
```

登录后请求头携带 `Authorization: Bearer <token>`。

主要接口（完整说明见 [docs/api.md](docs/api.md)）：

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/auth/register` | 注册 |
| POST | `/api/auth/login` | 登录 |
| GET | `/api/me` | 我的资料 |
| GET | `/api/friends` | 好友列表 |
| POST | `/api/friends/request` | 好友申请 |
| GET | `/api/chats` | 会话列表 |
| POST | `/api/chats/private` | 创建 / 复用单聊 |
| POST | `/api/chats/group` | 创建群聊 |
| GET | `/api/chats/{id}/messages` | 拉消息 |
| POST | `/api/chats/{id}/messages` | 发消息 |
| POST | `/api/upload` | 上传文件（原始字节） |
| GET | `/api/files/{id}` | 下载文件 |
| GET | `/api/updates` | 增量拉取 |

---

## 测试

```powershell
powershell -ExecutionPolicy Bypass -File run-tests.ps1
```

覆盖内容：

| 套件 | 项数 | 说明 |
|---|---|---|
| `server/selftest.py` | 28 | 注册登录、好友、单聊、群聊、文件、增量、权限 |
| `server/selftest2.py` | 22 | 重复申请、非成员权限、非法类型、分页、登出失效 |
| `server/contract_test.py` | 43 | 服务端返回字段与客户端解析假设逐项比对 |
| `test/ModelsTest.java` | 35 | 用真实响应 fixture 验证 Models / Ui 解析 |
| `server/stresstest.py` | — | 12 用户并发、96 条消息、校验总数与错误数 |

---

## 部署

见 [docs/deploy.md](docs/deploy.md)：systemd 单元、nginx 反向代理（含
`client_max_body_size`）、HTTPS、每日备份与登录限流。

---

## 说明

- 客户端不读取通讯录、短信、通话记录，不含广告与统计 SDK。
- 服务端仅使用 Python 标准库与 SQLite，数据不经过第三方平台。
- 本项目用于自建通讯服务与学习交流，请勿用于未经授权的用途。

## 许可

MIT License，见 [LICENSE](LICENSE)。
