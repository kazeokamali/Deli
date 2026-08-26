# Takeout Platform

一个采用模块化单体架构的 Java 外卖业务项目，目标是完成可运行、可测试、可部署，并能逐步演进到高并发与微服务的完整后端系统。

## 当前能力

- Maven 多模块：`takeout-common`、`takeout-model`、`takeout-server`
- 统一 API 响应、业务异常和参数校验
- MySQL 8.4、MyBatis-Plus、Flyway 数据库迁移
- BCrypt 密码存储与数据库管理员账号
- Spring Security 无状态认证
- HMAC-SHA256 JWT 签发、验签和角色授权
- 管理员登录与员工 CRUD、密码重置
- Actuator 健康检查和 OpenAPI/Swagger UI
- H2 + MockMvc 集成测试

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
```

需要 `ADMIN` 角色的 Bearer JWT：

```text
GET    /api/admin/employees
GET    /api/admin/employees/{id}
POST   /api/admin/employees
PUT    /api/admin/employees/{id}
PUT    /api/admin/employees/{id}/password
DELETE /api/admin/employees/{id}
```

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
