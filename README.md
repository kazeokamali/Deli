# Takeout Platform

一个采用模块化单体架构的 Java 外卖业务项目，目标是完成可运行、可测试、可部署，并能逐步演进到高并发与微服务的完整后端系统。

## 当前能力

- Maven 多模块：`takeout-common`、`takeout-model`、`takeout-server`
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
- 购物车结算、订单快照、模拟支付与退款、订单履约状态机
- 订单分页筛选、用户数据隔离、购物车行锁与订单乐观锁
- Redis 持久化店铺营业状态，关店时阻止创建订单
- 用户催单、订单状态事件和带 JWT 鉴权的 STOMP/WebSocket 实时通知
- Actuator 健康检查和 OpenAPI/Swagger UI
- H2 + MockMvc 集成测试和真实 WebSocket 端到端测试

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

应用启动时，Flyway 会自动执行数据库迁移。若数据库中不存在初始管理员，应用会使用以下环境变量创建一个：

```text
BOOTSTRAP_ADMIN_USERNAME
BOOTSTRAP_ADMIN_PASSWORD
BOOTSTRAP_ADMIN_DISPLAY_NAME
```

## 测试

测试使用 H2 的 MySQL 兼容模式，不要求本机 MySQL 正在运行：

```powershell
mvn -B clean test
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
POST   /api/user/orders/{id}/cancel
POST   /api/user/orders/{id}/remind
```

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
实时消息。

Swagger UI：`http://localhost:8080/swagger-ui.html`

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
├── takeout-server   Controller、Service、Mapper、安全与配置
├── deploy           Docker Compose 本地基础设施
└── docs             架构和项目路线图
```

后续开发计划见 [docs/ROADMAP.md](docs/ROADMAP.md)。
