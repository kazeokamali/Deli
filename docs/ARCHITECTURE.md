# 架构说明

## 为什么先做模块化单体

外卖项目的难点不在于一开始就拆很多服务，而在于把业务边界、数据模型、事务边界和接口契约设计清楚。模块化单体更适合第一阶段学习：

- 调试成本低
- 本地启动简单
- 可以先把业务闭环做完整
- 后续能按已有模块边界拆微服务

## 当前模块

```text
takeout-platform
├── takeout-common
├── takeout-model
└── takeout-server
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
- 后续数据库 Entity

### takeout-server

放应用启动和业务实现，例如：

- Controller
- Service
- 全局异常处理
- 后续数据库 Mapper、Redis、MQ 配置

## 后续微服务拆分方向

当单体项目完成订单主链路后，可以按下面边界拆分：

- `takeout-gateway`：统一入口、鉴权、限流
- `takeout-user-service`：用户、地址、会员
- `takeout-merchant-service`：商家、员工、角色权限
- `takeout-product-service`：分类、菜品、套餐、库存
- `takeout-order-service`：购物车、订单、订单状态机
- `takeout-pay-service`：支付单、退款单、支付回调
- `takeout-notification-service`：WebSocket、短信、站内消息

