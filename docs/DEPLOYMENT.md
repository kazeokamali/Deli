# 部署说明

## 部署组成

完整容器环境包含：

- Nginx：统一 HTTP 和 WebSocket 入口
- Spring Boot：无状态 API、定时任务和实时通知
- MySQL 8：业务数据与 Flyway 迁移记录
- Redis 7：店铺营业状态
- Docker Volume：MySQL、Redis 和上传图片持久化

## 首次启动

在项目根目录创建本地配置：

```powershell
Copy-Item .env.example .env
```

至少修改以下值，不能把真实值提交到 Git：

```text
MYSQL_ROOT_PASSWORD
MYSQL_PASSWORD
JWT_SECRET
BOOTSTRAP_ADMIN_PASSWORD
PAYMENT_CALLBACK_SECRET
```

`JWT_SECRET` 和 `PAYMENT_CALLBACK_SECRET` 均应使用至少 32 位的独立随机值。然后构建并启动：

```powershell
docker compose --env-file .env -f deploy/docker-compose.yml --profile full up -d --build
docker compose --env-file .env -f deploy/docker-compose.yml --profile full ps
```

默认入口：

```text
API 与 Swagger  http://localhost:8080
健康检查        http://localhost:8080/actuator/health
WebSocket       ws://localhost:8080/ws
```

端口可通过 `.env` 中的 `HTTP_PORT` 修改。应用启动时自动执行 Flyway 迁移，并在数据库为空时
创建初始管理员。

## 日常运维

查看日志：

```powershell
docker compose --env-file .env -f deploy/docker-compose.yml --profile full logs -f app
docker compose --env-file .env -f deploy/docker-compose.yml --profile full logs -f nginx
```

更新代码后重新构建应用：

```powershell
docker compose --env-file .env -f deploy/docker-compose.yml --profile full up -d --build app nginx
```

停止容器但保留数据：

```powershell
docker compose --env-file .env -f deploy/docker-compose.yml --profile full down
```

不要在需要保留数据时添加 `-v`；该参数会删除数据库、Redis 和上传文件的数据卷。

## 上云前检查

- 使用云数据库或定期备份 MySQL 数据卷
- 使用域名与 HTTPS，并将 WebSocket 的 `wss://` 一并代理
- 将密码和密钥放入服务器环境变量或密钥管理服务
- 把 `WEBSOCKET_ALLOWED_ORIGIN_PATTERN` 限制为真实前端域名
- 默认不对公网暴露 MySQL 和 Redis 端口
- 为日志接入集中采集，并对 `/actuator/health` 配置监控告警
- 先在测试环境执行数据库迁移和回归测试，再更新生产容器

当前 Compose 保留 MySQL、Redis 的宿主机端口，方便本地学习和调试。部署到公网服务器时，
应删除这两个服务的 `ports`，只允许 Docker 内部网络访问。
