# Takeout Platform

一个采用模块化单体架构的 Java 外卖业务项目，目标是完成可运行、可测试、可部署，并能逐步演进到高并发与微服务的完整后端系统。

## 当前能力

- Maven 多模块：`takeout-common`、`takeout-model`、`takeout-server`
- Spring Modulith 领域模块：身份、商品、订单、门店、通知和共享基础设施
- 架构测试自动阻止循环依赖、未声明依赖和跨模块访问内部实现
- 统一 API 响应、业务异常和参数校验
- MySQL 8.0、MyBatis-Plus、Flyway 数据库迁移
- BCrypt 密码存储与数据库管理员账号
- Spring Security 无状态认证
- HMAC-SHA256 JWT 签发、验签和角色授权
- 管理员登录与员工 CRUD、密码重置
- 分类、菜品与套餐管理，支持分页筛选、启停和跨领域引用约束
- 套餐与菜品的多对多明细管理和事务更新
- JPEG、PNG、WebP 图片上传，本地存储和公开静态访问
- 用户端可售分类、菜品与套餐查询
- 普通用户注册登录，以及 `ADMIN`、`STAFF`、`USER` 角色隔离
- 用户地址簿、默认地址切换和跨用户数据隔离
- 购物车商品合并、数量修改、全选、金额汇总和清空
- 购物车结算、订单快照、支付单、签名回调、退款与订单履约状态机
- `Idempotency-Key` 防重复下单、支付回调幂等和超时未支付订单自动关闭
- 订单分页筛选、用户数据隔离、购物车行锁与订单/支付单乐观锁
- Redis 持久化店铺营业状态，关店时阻止创建订单
- 用户催单、订单状态事件和带 JWT 鉴权的 STOMP/WebSocket 实时通知
- 事务型 Outbox、提交后即时投递、指数退避重试、死信重放和多实例竞争认领
- Actuator 健康检查和 OpenAPI/Swagger UI
- H2 + MockMvc 集成测试、真实 WebSocket 端到端测试
- Testcontainers + MySQL 8.0 并发测试，验证幂等下单和 InnoDB 锁语义
- 请求链路 ID、慢请求日志、Docker/Nginx 完整部署和 GitHub Actions CI

## 环境要求

- Java 21+
- Maven 3.9+
- Docker Desktop（本地 MySQL、Redis）

## 本地启动

复制本地环境变量模板：

```powershell
Copy-Item .env.example .env
```

`.env` 只用于本地开发且已被 Git 忽略。首次使用时至少应修改 `JWT_SECRET` 和管理员初始密码。

上传图片默认保存在 `./data/uploads`，并通过 `/uploads/**` 公开访问。可通过
`STORAGE_ROOT`、`STORAGE_PUBLIC_URL_PREFIX` 和 `STORAGE_MAX_IMAGE_SIZE` 调整；业务层依赖
`FileStorageService` 接口，后续可以替换成 MinIO 或云对象存储。

启动基础设施：

```powershell
docker compose --env-file .env -f deploy/docker-compose.yml up -d
docker compose --env-file .env -f deploy/docker-compose.yml ps
```

启动应用：

```powershell
mvn -B install
mvn -pl takeout-server spring-boot:run
```

也可以一次启动 MySQL、Redis、应用和 Nginx：

```powershell
docker compose --env-file .env -f deploy/docker-compose.yml --profile full up -d --build
```

完整容器环境默认从 `http://localhost:8080` 访问。生产部署步骤、健康检查和运维命令见
[docs/DEPLOYMENT.md](docs/DEPLOYMENT.md)。

应用启动时，Flyway 会自动执行数据库迁移。若数据库中不存在初始管理员，应用会使用以下环境变量创建一个：

```text
BOOTSTRAP_ADMIN_USERNAME
BOOTSTRAP_ADMIN_PASSWORD
BOOTSTRAP_ADMIN_DISPLAY_NAME
```

## 测试

大部分测试使用 H2 的 MySQL 兼容模式。Docker 可用时，Testcontainers 还会自动启动真实
MySQL 8.0，执行八线程并发幂等下单测试；Docker 不可用时只跳过该容器测试：

```powershell
mvn -B clean test
```

只运行模块边界或真实 MySQL 并发测试：

```powershell
mvn -B -pl takeout-server -am "-Dtest=ModularArchitectureTest" "-Dsurefire.failIfNoSpecifiedTests=false" test
mvn -B -pl takeout-server -am "-Dtest=OrderIdempotencyMySqlTest" "-Dsurefire.failIfNoSpecifiedTests=false" test
```

## 核心接口

公开接口：

```text
GET  /api/health
POST /api/admin/auth/login
POST /api/user/auth/register
POST /api/user/auth/login
GET  /api/catalog/categories
GET  /api/catalog/dishes?categoryId={categoryId}
GET  /api/catalog/set-meals?categoryId={categoryId}
GET  /api/store/status
POST /api/payments/mock/callback
GET  /uploads/{yyyy}/{MM}/{dd}/{filename}
```

需要 `ADMIN` 角色的 Bearer JWT：

```text
GET    /api/admin/employees
GET    /api/admin/employees/{id}
POST   /api/admin/employees
PUT    /api/admin/employees/{id}
PUT    /api/admin/employees/{id}/password
DELETE /api/admin/employees/{id}

GET    /api/admin/categories
GET    /api/admin/categories/{id}
POST   /api/admin/categories
PUT    /api/admin/categories/{id}
PUT    /api/admin/categories/{id}/status
DELETE /api/admin/categories/{id}

GET    /api/admin/dishes?page=1&size=10
GET    /api/admin/dishes/{id}
POST   /api/admin/dishes
PUT    /api/admin/dishes/{id}
PUT    /api/admin/dishes/{id}/status
DELETE /api/admin/dishes/{id}

GET    /api/admin/set-meals?page=1&size=10
GET    /api/admin/set-meals/{id}
POST   /api/admin/set-meals
PUT    /api/admin/set-meals/{id}
PUT    /api/admin/set-meals/{id}/status
DELETE /api/admin/set-meals/{id}

POST   /api/admin/files/images

GET    /api/admin/orders?page=1&size=10
GET    /api/admin/orders/{id}
POST   /api/admin/orders/{id}/accept
POST   /api/admin/orders/{id}/reject
POST   /api/admin/orders/{id}/ready
POST   /api/admin/orders/{id}/dispatch
POST   /api/admin/orders/{id}/complete

GET    /api/admin/store/status
PUT    /api/admin/store/status

GET    /api/admin/notifications/outbox/stats
GET    /api/admin/notifications/outbox?status=DEAD&limit=50
POST   /api/admin/notifications/outbox/{id}/replay
```

需要 `USER` 角色的 Bearer JWT：

```text
GET    /api/user/addresses
GET    /api/user/addresses/{id}
POST   /api/user/addresses
PUT    /api/user/addresses/{id}
PUT    /api/user/addresses/{id}/default
DELETE /api/user/addresses/{id}

GET    /api/user/cart
POST   /api/user/cart/items
PUT    /api/user/cart/items/{id}
PUT    /api/user/cart/selection
DELETE /api/user/cart/items/{id}
DELETE /api/user/cart

GET    /api/user/orders?page=1&size=10
GET    /api/user/orders/{id}
POST   /api/user/orders
POST   /api/user/orders/{id}/pay
POST   /api/user/orders/{id}/payment
GET    /api/user/orders/{id}/payment
POST   /api/user/orders/{id}/cancel
POST   /api/user/orders/{id}/remind
```

创建订单时推荐携带 8 到 64 位的 `Idempotency-Key`。同一用户用同一个键重试时会返回
第一次创建的订单，不会重复扣除购物车。`/pay` 是便于本地演示的同步模拟接口；更贴近实际
支付流程的是先创建 `/payment`，再由支付渠道调用公开回调。回调使用
`X-Payment-Signature` 携带 HMAC-SHA256 签名，签名密钥由 `PAYMENT_CALLBACK_SECRET` 配置。
重复的同一渠道流水会幂等返回原结果，不同流水重复支付会返回冲突。

## 实时通知

WebSocket 入口为 `ws://localhost:8080/ws`，使用 STOMP 协议。建立连接时需要在
STOMP `CONNECT` 帧中携带：

```text
Authorization: Bearer <accessToken>
```

允许订阅的地址：

```text
/topic/admin/orders  仅 ADMIN；接收新订单、催单和订单状态变化
/user/queue/orders   仅 USER；只接收当前用户自己的订单状态变化
/topic/store/status  任意已登录角色；接收 OPEN/CLOSED 营业状态变化
```

客户端不能向 `/app/**` 主动发送业务消息，所有状态改变仍通过经过参数校验、角色校验和
事务控制的 REST 接口完成。订单通知由事务提交后事件触发，数据库回滚时不会发送误导性的
实时消息。订单事件和业务状态写入同一个 MySQL 事务；发送失败会指数退避重试，超过上限
进入 `DEAD`，管理员可以查看并重放。通知携带稳定 `eventId`，客户端应以此去重。

Swagger UI：`http://localhost:8080/swagger-ui.html`

每个 HTTP 响应都会返回 `X-Request-Id`。客户端也可以主动传入该请求头，服务端日志会使用
相同 ID 关联请求；耗时超过 1 秒的请求会记录为慢请求警告。

登录示例：

```json
{
  "username": "admin",
  "password": "123456"
}
```

拿到 `accessToken` 后，请使用请求头：

```text
Authorization: Bearer <accessToken>
```

## 项目结构

```text
takeout-platform
├── takeout-common   统一响应、错误码、业务异常
├── takeout-model    Entity、DTO、VO、枚举
├── takeout-server   按 identity、catalog、ordering、store、notification、shared 划分
├── deploy           Docker Compose 本地基础设施
└── docs             架构和项目路线图
```

模块边界与关键权衡见 [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) 和
[docs/adr](docs/adr)，后续开发计划见 [docs/ROADMAP.md](docs/ROADMAP.md)。
