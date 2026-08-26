# Takeout Platform

这是一个从零开始构建的 Java 外卖业务项目，目标不是简单复刻教程，而是做成能写进简历、能讲清楚设计取舍、能逐步扩展到高并发和微服务的完整项目。

## 当前定位

第一阶段采用模块化单体架构：

- `takeout-common`：统一返回、异常、错误码等通用能力。
- `takeout-model`：接口 DTO、VO 和后续实体模型。
- `takeout-server`：Spring Boot 启动模块、Controller、Service、配置。

等基础业务闭环稳定后，再按业务边界拆成用户、商品、订单、支付、通知等微服务。

## 技术路线

基础版会覆盖：

- Java 21、Maven 多模块、Spring Boot 3
- REST API、参数校验、统一异常处理、OpenAPI 文档
- MySQL、MyBatis-Plus、Redis、JWT、RBAC 权限
- Docker Compose 本地环境、Nginx、Linux 部署

进阶版会覆盖：

- Redis 缓存设计、缓存穿透/击穿/雪崩处理
- 分布式锁、接口幂等、防重复下单
- RabbitMQ 异步订单、消息可靠性、补偿机制
- 秒杀/高并发下单、库存扣减、限流与降级
- Spring Cloud Gateway、Nacos、OpenFeign、Sentinel、Seata
- CI/CD、日志追踪、监控指标、压测报告

## 快速启动

```powershell
mvn test
mvn -pl takeout-server spring-boot:run
```

启动后访问：

- 健康检查：`GET http://localhost:8080/api/health`
- Swagger UI：`http://localhost:8080/swagger-ui.html`
- 管理端登录：`POST http://localhost:8080/api/admin/auth/login`

演示登录请求：

```json
{
  "username": "admin",
  "password": "123456"
}
```

## 学习方式

每个阶段都保留三类产物：

- 可运行代码：接口、数据库、缓存、消息队列、测试。
- 设计说明：为什么这样拆模块，为什么这样建表，为什么需要缓存/MQ/限流。
- 简历表达：项目亮点、难点、指标、可讲述的问题和答案。

路线图见 [docs/ROADMAP.md](docs/ROADMAP.md)。

