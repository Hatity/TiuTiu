# 部署说明

目标环境：Ubuntu 22.04 / Python 3.10+ / nginx / 一个域名。

---

## 1. 服务端

```bash
# 目录
mkdir -p /root/chat
cd /root/chat

# 上传 server.py
scp server.py ubuntu@<server>:/tmp/server.py
sudo install -m 644 /tmp/server.py /root/chat/server.py

# 试运行
CHAT_HOST=127.0.0.1 CHAT_PORT=8000 python3 /root/chat/server.py
```

首次启动会在同目录生成 `chat.db` 与 `files/`。

### systemd

`/etc/systemd/system/natity-chat.service`：

```ini
[Unit]
Description=TiuTiu Chat API
After=network.target

[Service]
Type=simple
WorkingDirectory=/root/chat
ExecStart=/usr/bin/python3 /root/chat/server.py
Restart=always
RestartSec=3
StandardOutput=append:/var/log/natity-chat.log
StandardError=append:/var/log/natity-chat.log

[Install]
WantedBy=multi-user.target
```

```bash
sudo systemctl daemon-reload
sudo systemctl enable --now natity-chat
sudo systemctl status natity-chat --no-pager
```

---

## 2. nginx

```
location /api/ {
    client_max_body_size 40m;      # 必须加，默认 1m 会让 >1MB 的上传返回 413
    proxy_pass http://127.0.0.1:8000;
    proxy_http_version 1.1;
    proxy_set_header Host $host;
    proxy_set_header X-Real-IP $remote_addr;
    proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
    proxy_set_header X-Forwarded-Proto $scheme;
    proxy_read_timeout 60s;
    proxy_connect_timeout 5s;
}
```

下载站（可选）：

```
server {
    listen 443 ssl;
    server_name tt.example.com;
    root /var/www/tiutiu;

    location = /download/TiuTiu.apk {
        default_type application/vnd.android.package-archive;
        add_header Content-Disposition "attachment; filename=TiuTiu.apk" always;
    }
}
```

```bash
sudo nginx -t && sudo systemctl reload nginx
```

HTTPS 用 certbot：

```bash
sudo certbot --nginx -d tt.example.com --redirect
```

---

## 3. 备份

`/usr/local/bin/tiutiu-backup.sh`：

```sh
#!/bin/sh
set -e
DIR=/root/chat/backups
mkdir -p "$DIR"
STAMP=$(date +%Y%m%d-%H%M%S)
sqlite3 /root/chat/chat.db ".backup '$DIR/chat-$STAMP.db'"
tar -czf "$DIR/files-$STAMP.tgz" -C /root/chat files 2>/dev/null || true
find "$DIR" -type f -mtime +14 -delete
```

`/etc/cron.d/tiutiu-backup`：

```
17 4 * * * root /usr/local/bin/tiutiu-backup.sh >> /var/log/tiutiu-backup.log 2>&1
```

需要 `sqlite3`：`sudo apt-get install -y sqlite3`。

---

## 4. 客户端

改服务器地址（`android/src/org/natity/chat/Api.java`）：

```java
public static String BASE = "https://your-domain";
```

也可以用 App 内「编辑资料 → 服务器地址」修改，改完重新登录。

构建（无需 Gradle）：

```powershell
powershell -ExecutionPolicy Bypass -File build.ps1
```

依赖：

```
JDK 22
Android SDK build-tools 35.0.0
platforms;android-34
```

签名密钥首次构建时生成到 `keys/tiutiu.jks`。**请自行备份并妥善保管**，
丢失后无法对已安装的旧版本做覆盖升级。

---

## 5. 验证

```bash
curl -s https://your-domain/api/health

CHAT_BASE=https://your-domain python3 server/selftest.py
CHAT_BASE=https://your-domain python3 server/selftest2.py
CHAT_BASE=https://your-domain python3 server/contract_test.py
```

---

## 6. 排错

| 现象 | 原因 | 处理 |
|---|---|---|
| 上传图片返回 413 | nginx 默认 1 MB | 加 `client_max_body_size 40m` |
| 上传大文件超时 | `proxy_read_timeout` 太短 | 调到 60s 以上 |
| 登录频繁返回 429 | 触发限流 | 等 1 分钟，或调整 `RATE_LIMIT_LOGIN` |
| 消息只增不查 | 缺少 `after_id` | 轮询时带上次最大 id |
| HEAD 请求 501 | 旧版服务端未实现 | 使用当前 server.py |
| 数据库被锁 | 并发写过多 | 已启用 WAL；必要时降低客户端轮询频率 |
