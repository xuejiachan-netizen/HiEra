---
name: hiera-infra-migration
description: HiEra 基础设施与运维规范。在把内存仓储替换为 PostgreSQL/Redis/Kafka、修改 docker-compose、Keycloak、MinIO、部署配置、端口、Actuator 或认证鉴权时使用。
---

# HiEra 基础设施迁移

## 何时使用

- 替换 `InMemoryLedger`、`PaymentRepository`、`ApprovalService`、`SessionManager`；
- 接入 PostgreSQL、Redis、Kafka、Keycloak、MinIO、OpenSearch；
- 修改 `deploy/compose/docker-compose.yml`；
- 修改端口、代理、Actuator；
- 增加认证、RBAC、租户隔离；
- 处理部署或本地环境启动问题。

## 当前事实

`deploy/compose/docker-compose.yml` 定义了：

- PostgreSQL 18；
- Redis 8；
- Kafka 4.1；
- Keycloak 26.4；
- MinIO。

但后端代码当前没有连接这些服务。

当前内存实现：

- `PaymentRepository`：ConcurrentHashMap + 幂等键索引；
- `InMemoryLedger`：ConcurrentSkipListMap 式链式事件；
- `ApprovalService`：内存队列；
- `SessionManager`：内存会话。

`HieraConfiguration` 是 Bean 装配中心；优先替换接口实现，不改领域调用方。

## 迁移原则

1. 保持领域接口稳定；先为持久化实现写接口契约测试。
2. 使用构造器注入；不在领域模块引入 Spring Data/JDBC 依赖。
3. 所有基础设施配置外部化到 `application.yml` 或 profile。
4. 本地 compose 只用于开发；不要将默认密钥或示例密码用于生产。
5. 每个迁移独立可回退，不把“换数据库”和“改业务规则”混在一次提交里。
6. 明确数据保留、迁移脚本和回滚路径。

## PostgreSQL

适合承载支付、审批、账本、策略版本、租户与用户等持久化数据。

设计要点：

- 金额用 `NUMERIC`，不要用浮点；
- 支付 id 与幂等键建唯一约束；
- 账本 sequence 按支付或全局唯一，写入与 hash 计算原子化；
- 审批任务状态变更需要并发控制；
- 多租户查询必须带 tenant 条件；
- 事务边界在应用服务层，不让 Controller 管理事务。

## Redis

适合：

- 幂等键短期缓存；
- 会话缓存；
- 限流计数；
- 审批通知去重。

不要把 Redis 当权威账本，也不要在未确认持久化策略前把支付状态只放 Redis。

## Kafka

适合：

- 账本事件投影；
- 通知；
- 对账任务；
- 审计归档。

注意：

- 事件发送与数据库写入要考虑 outbox / 事务一致性；
- 消费者必须幂等；
- 消息顺序要求要明确到分区键；
- 不要把 Kafka 当同步支付执行路径，除非重新评估延迟与失败语义。

## 认证、RBAC、租户隔离

当前后端无 Spring Security，前端角色是 mock。

接入 Keycloak/OIDC 时：

- JWT 声明映射到权限模型；
- 前端只做展示控制，服务端必须强制鉴权；
- 所有查询和写入强制 tenant scope；
- API Key 只展示一次明文，之后只存前缀/摘要；
- 不要在日志中记录 token、credential、完整 key。

## 端口

当前事实（已统一）：

- 后端 `application.yml`：18880；
- smoke 脚本：18880；
- `README.md`：18880；
- 前端 Vite 开发端口：3880，代理 `/v1` 到 `18880`。

修改端口时要同步代码配置、前端代理、README 与 smoke 脚本，并实际跑一次联调。

## Observability

当前只有 Actuator `health,info,metrics`，暴露在 `application.yml`。

接入 OTel 时优先覆盖：

- paymentId / idempotencyKey / tenantId trace context；
- 策略决策耗时；
- 协议执行耗时；
- 账本写入失败；
- 审批超时。

不要记录敏感凭证或完整支付 payload。

## 验证

```bash
docker compose -f deploy/compose/docker-compose.yml up -d
cd backend && mvn test
cd backend && ./scripts/smoke-test.sh
cd frontend && pnpm build
```

迁移后必须验证：

- 进程重启数据不丢失；
- 幂等键跨重启仍有效；
- 账本链完整；
- 并发写入无重复 sequence；
- 租户间数据不可见；
- 认证失败返回统一错误体。
