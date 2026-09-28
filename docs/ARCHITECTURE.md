# 架构说明

## 为什么先做模块化单体

外卖项目的难点不在于一开始就拆很多服务，而在于把业务边界、数据模型、事务边界和接口契约设计清楚。模块化单体更适合第一阶段学习：

- 调试成本低
- 本地启动简单
- 可以先把业务闭环做完整
- 后续能按已有模块边界拆微服务

## 两层模块结构

项目同时使用 Maven 构建模块和 Spring Modulith 业务模块。两者解决的问题不同：Maven 模块
控制编译依赖和制品，业务模块控制 `takeout-server` 内部的领域边界。

```text
takeout-platform
├── takeout-common
├── takeout-model
└── takeout-server
    ├── shared          配置、异常处理和通用基础设施
    ├── identity        管理员、用户、JWT 和权限
    ├── catalog         分类、菜品、套餐和文件存储
    ├── ordering        地址、购物车、订单和支付
    ├── store           营业状态
    └── notification    领域通知和 WebSocket
```

### takeout-common

放跨模块通用能力，例如：

- `ApiResponse`
- `ErrorCode`
- `BusinessException`

### takeout-model

放接口层和业务层共享的数据结构，例如：

- 请求 DTO
- 响应 VO
- 数据库 Entity

### takeout-server

业务代码按领域放置，而不是按 `controller/service/mapper` 横向堆放。每个模块根包是公开 API，
`internal` 子包是模块私有实现。例如订单模块可以调用公开的
`PurchasableProductService`，但不能直接调用商品模块的 `DishMapper`。

当前允许的依赖方向：

```text
identity ------> shared
catalog -------> shared
store ---------> shared, notification
notification --> shared
ordering ------> shared, identity, catalog, store, notification
```

每个模块通过 `@ApplicationModule(allowedDependencies = ...)` 声明依赖白名单。
`ModularArchitectureTest` 使用 Spring Modulith 和 ArchUnit 检查：

- 业务模块之间不能形成循环依赖
- 只能依赖白名单中的模块
- 其他模块不能访问 `internal` 实现
- 测试自动生成 PlantUML 组件图和模块画布到 `target/spring-modulith-docs`

因此边界不是文档约定，而是持续集成中的可执行规则。选择这一结构的完整理由见
[ADR-0001](adr/0001-modular-monolith.md)。

## 当前管理端认证链路

```text
登录请求
  -> AdminAuthController
  -> AdminAuthService 查询 admin_user
  -> BCrypt 校验密码
  -> TokenService 签发 JWT

受保护请求
  -> Spring Security 校验 JWT 签名、签发方和过期时间
  -> 将 roles claim 转换为 ROLE_* 权限
  -> @PreAuthorize 执行业务角色校验
  -> Controller -> Service -> MyBatis-Plus -> MySQL
```

服务端不保存登录 Session，JWT 中只放用户 ID、用户名和角色，不放密码等敏感信息。员工被禁用后，已签发 Token 会在过期前继续有效；后续 Redis 阶段会增加 Token 版本或黑名单，实现主动失效。

普通用户使用相同的 JWT 签名和校验基础设施，但 Token 中角色固定为 `USER`。管理端控制器要求 `ADMIN`，用户地址和购物车控制器要求 `USER`，因此即使两张用户表出现相同 ID，也不能跨角色调用接口。用户业务接口只从 JWT 的 `uid` 读取当前用户，不接收前端提交的 `userId`。

数据库结构使用 Flyway 版本化管理。Docker Compose 只负责启动 MySQL 和 Redis，不再通过容器初始化目录执行一次性 SQL。

## 商品目录

目录模块包含分类、菜品和套餐，并区分管理端模型与用户端展示模型。管理端可以查看启停状态和审计时间，公开接口只返回用户点餐所需字段。

```text
管理端请求
  -> AdminCategoryController / AdminDishController / AdminSetMealController
  -> CategoryService / DishService / SetMealService 执行业务约束
  -> MyBatis-Plus Mapper
  -> MySQL

用户端请求
  -> CatalogController
  -> 只查询 enabled = true 的分类、菜品和套餐
```

当前核心约束：

- 菜品只能属于 `DISH` 类型分类
- 启用菜品时，所属分类必须启用
- 分类中仍有启用菜品时不能停用分类
- 分类被任何菜品引用时不能删除或改成套餐分类
- 套餐只能属于 `SET_MEAL` 类型分类，并且必须包含至少一个菜品
- 启用套餐只能引用启用菜品，套餐明细中的菜品不能重复
- 启用套餐引用的菜品不能停用；任何套餐引用的菜品不能删除
- 套餐分类中仍有启用套餐时不能停用，被套餐引用时不能删除或改变类型
- 菜品名称唯一，金额使用 `BigDecimal` 和数据库 `DECIMAL(10, 2)`
- 列表分页由 MyBatis-Plus 分页拦截器在数据库层完成

套餐和菜品通过 `set_meal_dish` 中间表建立多对多关系。创建和更新套餐时，套餐主表与全部明细在同一个 Spring 事务中提交；任一步失败都会整体回滚。列表响应会批量加载分类和明细，避免逐条查询产生 N+1 问题。

## 图片存储

管理端通过 `POST /api/admin/files/images` 上传图片。当前实现流程如下：

```text
Multipart 请求
  -> Spring Security 校验 ADMIN 角色
  -> LocalFileStorageService 校验大小、MIME 和文件头
  -> 按 yyyy/MM/dd/UUID.ext 写入本地目录
  -> 返回 objectName 和公开 URL
  -> WebMvc 资源映射通过 /uploads/** 提供只读访问
```

Controller 只依赖 `FileStorageService`，没有感知本地磁盘路径。后续接入 MinIO、阿里云 OSS 或 Amazon S3 时，可以新增接口实现并通过配置切换，而不用修改上传接口和商品业务。

## 用户、地址与购物车

用户注册时使用 BCrypt 保存密码哈希，注册成功后直接签发 `ROLE_USER` Token。地址与购物车数据都通过 `app_user` 外键归属用户，用户注销后的关联数据可以由数据库级联清理。

地址簿核心规则：

- 每个用户最多保存 20 条地址
- 第一条地址自动成为默认地址
- 设置新默认地址和取消旧默认地址在同一事务内完成
- 默认地址不能直接取消，只能切换到另一条地址
- 删除默认地址后，自动选择最近更新的一条作为新默认地址
- 查询、修改和删除始终同时匹配地址 ID 与当前用户 ID

购物车采用 `(user_id, item_type, item_id)` 唯一约束，同一菜品或套餐重复加入时合并数量。加入时校验商品和所属分类可售，并保存名称、价格和图片快照，列表直接计算行金额及选中总金额。

购物车中的价格只是展示快照，不是最终成交价格。创建订单时会重新查询商品状态与最新价格，再生成不可变的订单明细快照，这是防止价格篡改和处理商品变价的关键事务边界。

## 下单事务与订单状态机

下单不是简单地把购物车复制一份，而是一个完整事务：

```text
校验当前用户的收货地址
  -> SELECT ... FOR UPDATE 锁定已选购物车行
  -> 批量查询菜品、套餐和分类，重新校验可售状态与最新价格
  -> 写入订单主表和不可变订单明细快照
  -> 删除本次已结算的购物车行
  -> 提交事务
```

同一用户并发提交时，后到的请求必须等待购物车行锁；先到的事务提交并删除购物车后，后到请求读不到已选商品，因此不会重复生成订单。未选中的购物车行不会被删除。

订单保存下单时的收货人、电话、完整地址、商品名称、单价、数量和行金额。用户之后修改地址或管理员调整商品，不会改变历史订单。商品批量查询避免按购物车行逐条访问数据库造成 N+1 问题。

当前状态机：

```text
PENDING_PAYMENT
  -> PENDING_ACCEPTANCE       用户模拟支付
  -> CANCELLED                用户取消未支付订单

PENDING_ACCEPTANCE
  -> PREPARING                管理员接单
  -> CANCELLED + REFUNDED     用户取消或管理员拒单

PREPARING -> READY_FOR_DELIVERY -> DELIVERING -> COMPLETED
```

状态更新使用 MyBatis-Plus 乐观锁和 `version` 字段。并发处理同一订单时，只有持有当前版本的请求能更新成功，另一个请求收到冲突响应。

### 下单幂等与支付可靠性

客户端创建订单时可以提交 `Idempotency-Key`。服务端先在 `order_submission` 中以
`(user_id, idempotency_key)` 唯一约束占位，订单成功创建后再关联订单 ID。网络超时后的重复
请求直接返回原订单；并发使用同一个键时由数据库唯一约束兜底。幂等键按用户隔离，不能借此
读取其他用户的订单。

下单事务显式使用 `READ_COMMITTED`。唯一键冲突的插入会等待首个事务完成，随后普通一致性
读取即可看到已经提交的占位记录和订单 ID。这里不再使用 `SELECT ... FOR UPDATE`：真实
InnoDB 测试证明，多个失败插入持有共享记录锁后再同时升级排他锁会形成死锁。该行为由
Testcontainers 中的八线程 MySQL 8.0 测试覆盖，详见
[ADR-0002](adr/0002-idempotent-checkout-concurrency.md)。

支付使用独立的 `payment_order`，业务订单与支付单一对一，渠道流水号全局唯一。流程如下：

```text
用户创建支付单 PENDING
  -> 模拟支付渠道完成支付
  -> POST /api/payments/mock/callback + X-Payment-Signature
  -> HMAC-SHA256 验签、金额校验、支付单行锁
  -> 支付单 SUCCESS + 订单 PENDING_ACCEPTANCE/PAID
  -> 事务提交后推送新订单通知
```

完全相同的渠道流水重复回调会返回既有结果，不会重复更新订单。订单已取消后才到达的成功回调
会被记录为 `REFUNDED`，体现真实系统需要处理的支付与订单异步时序。定时任务分批扫描超过
支付期限的 `PENDING_PAYMENT` 订单，通过订单乐观锁确保只有一个实例关闭成功，同时将待支付
支付单改为 `CLOSED`。以后接入微信支付或支付宝时，可以保留支付单、幂等、事务和状态机，
仅替换渠道下单与验签适配器。

## 营业状态与实时通知

店铺营业状态是读取频繁、数据量极小、需要多个应用实例共享的动态数据，因此保存在 Redis
键 `takeout:store:status` 中，而不是每次查询 MySQL。首次访问时使用 `SETNX` 写入默认状态，
管理员通过 REST 接口切换 `OPEN` 或 `CLOSED`；下单事务进入地址和购物车查询之前先校验营业
状态，关店时立即返回冲突响应。

`StoreStatusRepository` 隔离具体存储实现：正式环境使用 `StringRedisTemplate`，测试环境使用
线程安全的内存实现。这使业务服务和测试都不需要知道 Redis API。

实时通知使用 STOMP over WebSocket：

```text
HTTP 握手 /ws
  -> STOMP CONNECT 携带 Bearer JWT
  -> JwtStompChannelInterceptor 验签并建立 USER:{id} / ADMIN:{id} Principal
  -> SUBSCRIBE 时再次校验目标地址和角色

管理员主题  /topic/admin/orders
用户队列    /user/queue/orders
营业状态    /topic/store/status
```

普通用户不能订阅管理员主题，管理员也不能订阅用户订单队列，未知订阅地址和客户端主动
`SEND` 都会被拒绝。用户队列通过 `convertAndSendToUser` 按 JWT 中的用户 ID 精确路由，避免
订单消息跨用户泄露。

订单服务只调用 `OrderNotificationPublisher`，不直接感知 WebSocket。发布器在当前业务事务中
写入 `notification_outbox`；如果调用者没有事务，`Propagation.MANDATORY` 会立即拒绝调用。
提交后的监听器负责低延迟唤醒，定时扫描负责进程崩溃后的恢复：

```text
订单状态更新 + 写入 PENDING outbox（同一事务）
  -> 提交成功 -> AFTER_COMMIT 唤醒 -> 原子认领 PROCESSING -> 推送 -> PUBLISHED
  -> 发送失败 -> PENDING + 下次重试时间 -> 指数退避
  -> 超过次数 -> DEAD -> 管理端人工重放

事务回滚 -> 订单和 outbox 一起回滚，不产生通知
提交后进程崩溃 -> 定时扫描重新发现 PENDING
worker 处理中崩溃 -> 锁超时后其他实例接管 PROCESSING
```

认领使用带状态条件的原子 `UPDATE`，多个应用实例可以同时扫描而不会并行处理同一条消息。
发送成功但写回 `PUBLISHED` 前崩溃仍可能造成重复，因此系统提供的是至少一次投递，不声称
恰好一次。每个消息携带稳定 `eventId`，客户端需要据此去重。完整权衡见
[ADR-0003](adr/0003-transactional-notification-outbox.md)。

门店状态的事实来源是 Redis，不能和 MySQL outbox 组成一个本地事务，因此仍采用即时广播。
当前使用 Spring 内置简单 Broker，适合单实例阶段；多实例部署时可以替换为 RabbitMQ STOMP
Broker Relay，outbox 投递状态机和业务侧发布接口可以保持不变。

## 后续微服务拆分方向

当单体项目完成订单主链路后，可以按下面边界拆分：

- `takeout-gateway`：统一入口、鉴权、限流
- `takeout-user-service`：用户、地址、会员
- `takeout-merchant-service`：商家、员工、角色权限
- `takeout-product-service`：分类、菜品、套餐、库存
- `takeout-order-service`：购物车、订单、订单状态机
- `takeout-pay-service`：支付单、退款单、支付回调
- `takeout-notification-service`：WebSocket、短信、站内消息
