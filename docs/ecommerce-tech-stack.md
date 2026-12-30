# 电商系统重构：技术选型评审与业务模块划分

> 目标：在 HiEra 目录原地重构为可运营的电商系统，覆盖**交易主链、支付、AI 商品搜索、推荐算法、高并发秒杀**。
> 日期：2026-12-22 ｜ 技术基线：JDK 25 LTS / Spring Boot 4.1.0 / Vue 3 / PostgreSQL 18 / Redis 8
> 本文是**架构评审 + 模块划分**文档；具体建表与代码在后续阶段落地。

---

## 0. 我的判断：先看清这件事的真实难度

上一版文档把「亿级并发」和「AI 搜索/推荐」写得比较满，但从产品视角看，它更像一份**秒杀 + 搜索 Demo 的技术方案**，而不是一个电商系统。真正的电商至少还有三块绕不开：**价格与营销、售后与履约、商家与运营后台**。缺了这些，用户下完单就断链，钱收了却退不了、货发不了、商品上不了架。

所以我的选型立场是：

1. **先做「可闭环」再做「高并发」**：P1 必须跑通「浏览 → 加购 → 结算 → 下单 → 支付 → 发货 → 确认收货 → 退款」完整资金与货物流转，再谈秒杀削峰。
2. **模块化单体起步，但按限界上下文切干净**：现阶段所有模块打进一个 jar，靠包边界 + 表归属 + 依赖方向强行隔离；只有秒杀独立部署。
3. **「亿级并发」是架构目标，不是 P0 的实现目标**：用分层漏斗与压测证明单链路能力，用 `user_id` 分片键和 Outbox 为演进留口子，不提前上 ShardingSphere / LDC / 多套 MQ。
4. **AI 要绑定到业务指标**：搜索和推荐不是摆一个大模型对话，必须能测 Recall@K、NDCG@K、CTR/CVR，并能降级到规则排序。

---

## 1. 本机环境与现状核实

| 组件 | 当前状态 | 说明 |
| --- | --- | --- |
| JDK | OpenJDK 25 (25+36) | 虚拟线程可用 |
| Maven | 3.9.4 | 已安装 |
| Node / pnpm | 20.19.0 / 10.18.3 | 已安装 |
| Docker | 28.2.2 | 已安装 |
| PostgreSQL | 18.6，`localhost:5432`，库 `hiera`，用户 `chenxuanjia`，**无密码** | 已存在 `payments` / `approval_tasks` / `ledger_events` 三张表与事务/幂等实现 |
| Redis | 8.0.2，`localhost:6379` | 已运行 |
| RocketMQ / Elasticsearch / Ollama | 未安装 | 分阶段引入，见 §9 |

现有后端是 12 个 Maven 模块（`hiera-common`、`hiera-mandate`、`hiera-ledger`、`hiera-policy-engine`、`hiera-protocol-*`、`hiera-agent-runtime`、`hiera-approval`、`hiera-orchestrator`、`hiera-api`、`hiera-app`），前端是 Vue 3 + Vite + TS。支付核心（幂等键唯一索引、支付/账本同事务、`pg_advisory_xact_lock` 保证哈希链连续）**已验证可用，应当保留并接入订单域**。

---

## 2. 技术选型逐层评审

图例：**保留** = 沿用原方案；**修正** = 需要改；**补充** = 原方案遗漏。

### 2.1 接入层

| 类别 | 结论 | 选型 | 理由 |
| --- | --- | --- | --- |
| 前端 | 保留 | Vue 3 + Vite + TS + Pinia + Element Plus | 沿用现有工程，改造成本最低 |
| 网关 | **修正** | **P0-P2 用 Spring Boot 过滤器 + Redis Lua 限流；拆分服务时再上 Spring Cloud Gateway** | 模块化单体阶段引入独立网关只会多一跳、多一套部署，收益为负 |
| 限流熔断 | 补充 | Redis Lua 分布式限流 + Resilience4j | 网关层（IP/用户）、应用层（SKU/活动）、库存层（准入）三级限流 |
| 静态化 | 保留 | Nginx + 商品详情页缓存（演进 CDN） | 热点商品详情页是秒杀第一道闸门 |

### 2.2 应用与数据访问层

| 类别 | 结论 | 选型 | 理由 |
| --- | --- | --- | --- |
| JDK / 框架 | 保留 | JDK 25 / Spring Boot 4.1.0 | 虚拟线程 + Scoped Values 承载高并发 IO；本地缓存可离线构建 |
| 服务通信 | 保留 | 模块化单体 → 演进 gRPC | 现阶段用 Spring 事件 + MQ，不引入 RPC |
| 分布式 ID | 补充 | Snowflake（订单号含时间戳与分片位） | 订单号趋势递增、便于分库分表，避免 UUID 索引页分裂 |
| 定时任务 | **补充** | XXL-Job（或 `@Scheduled` + PG advisory lock） | 超时关单兜底、库存对账、Outbox 补偿、索引重建都需要可靠调度 |
| ORM | 保留 | **MyBatis-Plus 3.5.19 + JdbcTemplate 混合** | 常规 CRUD 用 `BaseMapper`/Wrapper；扣库存、账本、向量检索用原生 SQL |
| 主库 | 保留 | PostgreSQL 18 | NUMERIC 金额、JSONB、pgvector、分区表、SSI；沿用本机 |
| 缓存 | **修正** | Redis 8，但**购物车以 DB 为真源，Redis 做读写缓存** | Redis 单点/容量受限，购物车不能只放 Redis；秒杀库存才是 Redis 主导 |
| 分库分表 | 保留（演进） | ShardingSphere-JDBC 按 `user_id` 分片 | 订单表千万级 / 单库写入超阈值后再引入，P0-P3 不碰 |

> **MyBatis-Plus 使用边界**：`mybatis-plus-spring-boot4-starter:3.5.19`，不要同时引入 `mybatis-spring-boot-starter`；分页插件另加 `mybatis-plus-jsqlparser`。事务边界统一放在 Service 层，Mapper 不各自开事务。本地 Maven 缓存暂无 Boot 4 版 starter，接入时需要联网拉依赖。

### 2.3 消息队列

| 类别 | 结论 | 选型 | 理由 |
| --- | --- | --- | --- |
| 交易 MQ | 保留 | **RocketMQ 5.x**（Docker NameServer + Broker + Dashboard） | 延迟消息（30 分钟关单）、顺序消息（同一订单状态流转）、削峰 |
| 行为流 MQ | **修正** | **第一阶段仍用 RocketMQ 独立 Topic，不装 Kafka** | 两套 MQ 对单机和单人维护是负担；行为流吞吐上来后再拆 Kafka |
| Java 客户端 | **补充** | `rocketmq-client-java:5.2.2`（gRPC）或 `rocketmq-v5-client-spring-boot-starter:2.3.6`；Remoting 协议用 `rocketmq-client:5.3.1` | 注意 `rocketmq-client-java` 没有 5.3.x，且 Boot 4 兼容性需实测 |

> **一致性口径修正**：**不要混用「RocketMQ 事务消息」和「Outbox 本地消息表」**。本项目统一采用 **Outbox 本地消息表 + 定时Relay补偿**：业务数据与 `outbox_events` 在同一个 PG 本地事务提交，Relay 扫描未发送记录投递 MQ，消费端按 `event_id` 幂等。它比事务消息更容易调试、跨存储（ES/向量库）也统一。

### 2.4 搜索与 AI

| 类别 | 结论 | 选型 | 理由 |
| --- | --- | --- | --- |
| 全文检索 | 保留 | Elasticsearch 9（Docker，中文分词插件） | BM25、高亮、属性聚合、多条件筛选是电商标配 |
| 语义向量 | **修正** | pgvector `vector(1024)` + `bge-m3` | **中文电商场景 `bge-m3` 优于英文向的 `nomic-embed-text`**；bge-m3 输出 1024 维，不是原文档写的 768 |
| 混合召回 | 保留 | ES BM25 + pgvector 语义 → RRF 融合 | 型号/品牌精确词走 BM25，自然语言描述走向量；RRF 只按排名融合 |
| Rerank | **修正** | `tiebreak serve --ollama` 暴露 `/v1/rerank`（或 llama.cpp / vLLM） | **Ollama 截至 2026 年没有原生 `/rerank` 端点**，需独立 rerank 服务；`qllama/bge-reranker-v2-m3` GGUF 可用 |
| LLM | 保留 | Ollama + Qwen（可切 DeepSeek/OpenAI） | Query 改写、槽位抽取、AI 导购解释；必须设超时与降级 |
| 索引同步 | **补充** | 商品变更 → Outbox → MQ → ES/pgvector 幂等 upsert，带 `version` 防乱序 | 双写必有乱序与丢消息，必须有版本号与重建任务 |
| 效果评估 | 补充 | 离线评测集 Recall@K / NDCG@K / MRR；在线 CTR / CVR / 加购率 | 没有指标就无法判断 AI 是否真的比关键词搜索好 |

> **为什么不统一只用 ES？** ES 9 也支持 `dense_vector` + RRF，统一一套确实更省运维。但 pgvector 让向量与商品主数据同库、天然事务一致，且便于离线推荐做相似度计算。本项目选择 **ES 负责 BM25/筛选/聚合，PG 负责语义向量**，且**只在 PG 存一份向量真源**，避免 ES 与 PG 双向同步。

### 2.5 安全、风控与可观测（原文档基本空白）

| 类别 | 结论 | 选型 | 理由 |
| --- | --- | --- | --- |
| 认证授权 | 补充 | JWT + Refresh Token；买家/商家/运营/管理员 RBAC + 数据权限 | 商家只能看自己店铺订单 |
| 支付安全 | 保留并强化 | 金额服务端重算、支付回调验签、幂等键、防重放时间戳 | 绝不信任客户端价格 |
| 风控反作弊 | **补充** | 设备指纹 + IP/用户/ASA 多维限购 + 黑名单 + 秒杀准入令牌 | 秒杀最大威胁不是超卖而是羊毛党与脚本 |
| 隐私合规 | 补充 | 手机号/地址加密存储与日志脱敏、敏感操作审计 | 电商必然涉及 PII |
| 可观测 | 补充 | TraceId 贯穿全链路、OpenTelemetry + Actuator、业务指标（QPS/P99/超卖率/支付成功率） | 无追踪无法排查 MQ 异步链路 |
| 压测 | 补充 | JMeter / wrk + 影子库存与限流演练 | 给出真实 QPS、P99、零超卖证据 |

---

## 3. 原方案纠偏清单（汇总）

| # | 原文档问题 | 修正 |
| --- | --- | --- |
| 1 | `2.3 数据存储层` 表格少换行，`\|\| 分库分表` 破坏 Markdown 表格 | 已修 |
| 2 | 模块化单体却把 Spring Cloud Gateway 放 P0 | 先用内置过滤器 + Redis Lua，拆分时再引入 |
| 3 | 同时建议 RocketMQ + Kafka | 第一阶段只用 RocketMQ 不同 Topic |
| 4 | 购物车仅存 Redis Hash | DB 为真源 + Redis 缓存，支持多端与持久化 |
| 5 | `vector(768)` + `nomic-embed-text` | 中文电商改 `bge-m3` + `vector(1024)` |
| 6 | 「Ollama + bge-reranker」 | Ollama 无 rerank API，改用 `tiebreak` / vLLM 独立服务 |
| 7 | Outbox + 事务消息口径混用 | 统一 Outbox 本地消息表 |
| 8 | 缺失价格中心、营销中心、结算、售后、履约、商家运营、风控、通知、数据 | 见 §4 模块划分 |
| 9 | 「亿级并发」缺少触发演进的量化阈值 | 见 §8 演进触发条件 |

---

## 4. 业务模块与限界上下文划分

按 **核心域 / 支撑域 / 通用域** 分层，每个上下文**拥有自己的表**，跨上下文只能通过 **ID 引用 + 领域事件**，禁止直接 JOIN 别人的表。

### 4.1 核心域（决定业务竞争力）

| 上下文 | 职责 | 拥有的核心数据 | 关键不变量 |
| --- | --- | --- | --- |
| **商品目录 Catalog** | 类目树、品牌、SPU/SKU、规格属性、图文、上下架、审核 | `categories`, `brands`, `spus`, `skus`, `sku_attributes` | SKU 唯一编码；价格不属于目录 |
| **价格 Pricing** | 基础价、会员价、促销价、价格有效期、价格快照 | `prices`, `price_snapshots` | **订单只认下单时刻快照价，绝不回查实时价** |
| **库存 Inventory** | 可售/预占/已售、锁库、释放、扣减、库存对账 | `inventory`, `inventory_reservation`, `inventory_ledger` | `sale_limit = available + reserved + confirmed`；条件 UPDATE 防超卖 |
| **营销 Promotion** | 优惠券、满减、限时折扣、秒杀活动配置、限购规则 | `coupons`, `user_coupons`, `promotions`, `seckill_campaigns` | 优惠叠加互斥与封顶；发券幂等 |
| **购物车 Cart** | 加购、改数量、勾选、失效 SKU 清理、跨端同步 | `cart_items`（DB 真源）+ Redis 缓存 | 数量不超过库存与限购 |
| **结算 Checkout** | 汇总勾选 SKU → 实时算价 → 用券/促销 → 运费 → 应付金额 → 生成幂等结算单 | `checkout_quotes`（短时快照） | **价格与优惠在服务端重算，不信任客户端金额** |
| **交易订单 Order** | 主单/子单、状态机、价格快照、幂等下单、超时关单、拆单 | `orders`, `order_items`, `order_state_logs` | 状态机单向流转；`UNIQUE(idempotency_key)` |
| **支付 Payment**（复用 HiEra） | 支付单、渠道 SPI、幂等、回调验签、资金账本哈希链、对账 | `payments`, `payment_attempts`, `ledger_events`, `reconciliations` | 支付状态与账本事件同事务；幂等键唯一 |
| **售后 AfterSales** | 退款/退货/换货、审核、退库存、退券、退账本 | `after_sales`, `refunds`, `return_shipments` | 退款金额 ≤ 实付且可多次部分退；幂等回调 |

> 为什么把 **Pricing 与 Promotion 从 Catalog/Order 拆出来**：价格与促销是电商变更最频繁、规则最复杂的部分，与商品主数据和订单状态机耦合会迅速腐化；同时订单必须持有价格快照，才能扛住后续改价。

### 4.2 支撑域（保障核心域运转）

| 上下文 | 职责 | 拥有的核心数据 |
| --- | --- | --- |
| **秒杀 Seckill**（独立部署） | 活动准入、用户去重、Redis Lua 原子预扣、MQ 异步下单、排队状态查询 | `seckill_quota`, Redis Lua 脚本、排队结果 |
| **履约 Fulfillment** | 发货、物流单、签收、分仓、运费模板、商家结算 | `shipments`, `logistics_traces`, `merchant_settlements` |
| **搜索 Search-AI** | Query 理解、ES BM25 + pgvector 混合召回、RRF、Rerank、搜索词与效果日志 | `product_embeddings`, `search_logs`, `search_eval_datasets` |
| **推荐 Recommend** | 行为采集、用户/商品画像、多路召回、粗排/精排/重排、A/B 实验 | `user_behaviors`, `user_profiles`, `item_stats`, `ab_experiments` |
| **风控 Risk** | 设备指纹、限购、黑名单、脚本识别、订单/支付风险评分 | `risk_rules`, `risk_events`, `device_fingerprints`, `blacklists` |
| **通知 Notify** | 短信/邮件/站内信/WebSocket 订单状态推送、模板与发送记录 | `notify_templates`, `notify_records` |

### 4.3 通用域与平台能力

| 上下文 | 职责 |
| --- | --- |
| **用户与权限 IAM** | 注册登录、JWT、会员等级、收货地址、RBAC、商家账号 |
| **商家与运营后台 Merchant/Admin** | 店铺入驻、商品/活动/订单审核、客服工单、人工改价与退款审批、数据看板 |
| **内容与评价 Review** | 商品评价、晒单、问答、举报（支撑转化与搜索质量） |
| **事件与集成 Integration** | Outbox Relay、MQ 消费者、ES/向量索引投影、补偿任务、对账调度 |
| **平台基础 Platform** | 统一错误码、Snowflake ID、金额类型、审计日志、 TraceId、限流、定时任务 |

### 4.4 模块依赖规则（重要）

**箭头约定：`A -> B` 表示 A 依赖 B（调用方 → 被调用方）；依赖必须单向，不允许环。**

```text
全模块 -> Platform / Common            （Platform 不依赖任何业务模块）

Catalog      -> IAM
Pricing      -> Catalog
Promotion    -> Catalog, Pricing
Inventory    -> Catalog
Cart         -> Catalog, Inventory, Pricing, Promotion
Checkout     -> Cart, Pricing, Promotion, Inventory, Risk
Order        -> Checkout, Inventory, Pricing, Risk
Payment      -> Order                  （复用现有支付核心，接订单域）
AfterSales   -> Order, Payment, Inventory
Fulfillment  -> Order, Inventory

Seckill      -> Promotion, Inventory, Order, Risk   （只走公开 API + 事件，独立部署）
Search-AI    -> Catalog / Pricing / Inventory 只读投影（禁止写业务表）
Recommend    -> Catalog / Pricing / Inventory 只读投影 + 行为流
Integration  -> 订阅所有领域事件，负责 MQ / ES / 向量 / 通知投影
```

**三条硬规则**：
1. 下游不反向依赖上游；跨域只读通过**投影表 / API**，不跨库 JOIN。
2. 订单、支付、库存、售后之间不用分布式事务，用 **状态机 + Outbox + 补偿任务 + 幂等消费**达成最终一致。
3. 所有外部请求（下单、支付、退款、发券、扣库存）必须带幂等键，服务端落库校验。

---

## 5. 核心链路与状态机

### 5.1 常规交易链路

```text
浏览商品 → 加购 → 结算（服务端重算价格/优惠/运费）
  → 提交订单（本地事务：价格快照 + 库存条件预占 + Outbox 事件）
  → 支付单（复用 HiEra 幂等 + 账本哈希链）
  → 支付回调 → 订单转「已支付」+ 库存 confirmed
  → 发货 → 签收 → 完成 → 可评价 / 可申请售后
```

### 5.2 秒杀链路（漏斗）

```text
活动页静态化 → 网关/应用层限流 → 风控准入 + 领令牌
  → Redis Lua 原子预扣 + 用户去重
  → RocketMQ 异步下单，立即返回 202 Accepted（排队中，非成功）
  → 消费者批量落库 + DB 条件 UPDATE 最终护栏
  → 用户轮询 / WebSocket 查询真实订单结果
  → 超时未支付 → 延迟消息释放库存
```

> `202 Accepted` 的语义必须在前端明确为「排队中」，禁止展示为购买成功；库存守恒按 `sale_limit = available + reserved + confirmed` 定时对账。

### 5.3 关键状态机

| 实体 | 状态流转 |
| --- | --- |
| 订单 | `PENDING_PAY → PAID → SHIPPED → RECEIVED → COMPLETED`；`PENDING_PAY → CANCELLED / EXPIRED`；`PAID → REFUNDING → REFUNDED` |
| 支付 | `CREATED → PROCESSING → SUCCEEDED / FAILED / CLOSED`；每次状态变更写一条账本事件 |
| 售后 | `APPLIED → APPROVING → APPROVED → REFUNDING → COMPLETED / REJECTED` |
| 库存预占 | `RESERVED → CONFIRMED / RELEASED / EXPIRED` |

---

## 6. 数据库与一致性设计要点

### 6.1 核心表（按上下文归属）

| 归属上下文 | 表 | 关键点 |
| --- | --- | --- |
| IAM | `users`, `addresses`, `roles`, `user_roles` | PII 加密；地址快照随订单保存 |
| Catalog | `categories`, `brands`, `spus`, `skus`, `sku_attributes` | SKU 唯一编码；**价格归 Pricing 上下文，Catalog 不存价格** |
| Pricing | `prices`, `price_snapshots` | 生效时间区间；订单引用快照 ID |
| Promotion | `promotions`, `coupons`, `user_coupons`, `seckill_campaigns` | 领券/用券唯一约束防重复 |
| Inventory | `inventory`, `inventory_reservation`, `inventory_ledger` | 条件 UPDATE + 流水可对账 |
| Cart | `cart_items` | `UNIQUE(user_id, sku_id)`；Redis 缓存层 |
| Order | `orders`, `order_items`, `order_state_logs` | `UNIQUE(idempotency_key)`；`user_id` 分片键；`created_at` 分区 |
| Payment | `payments`, `payment_attempts`, `ledger_events`, `reconciliations` | 复用现有表与哈希链实现 |
| AfterSales | `after_sales`, `refunds`, `return_shipments` | `UNIQUE(order_item_id, 退款批次)` |
| Fulfillment | `shipments`, `logistics_traces`, `merchant_settlements` | 物流轨迹按 `shipment_id` 分区 |
| Search-AI | `product_embeddings` | `vector(1024)` + `sku_id` + `version` + 上下架过滤字段 |
| Recommend | `user_behaviors`, `user_profiles`, `ab_experiments` | 行为流按天分区，供离线计算 |
| Platform | `outbox_events`, `scheduled_jobs`, `audit_logs`, `idempotency_records` | Outbox `status/published_at/retry_count`；消费端按 `event_id` 去重 |

### 6.2 一致性策略

| 场景 | 方案 |
| --- | --- |
| 下单 + 库存 + Outbox | **同一 PG 本地事务**：条件 UPDATE 预占库存 + 写订单 + 写 Outbox |
| 订单创建 → 支付/通知/索引 | Outbox Relay 投递 RocketMQ，消费端按 `event_id` 幂等 |
| 秒杀 | Redis Lua 预扣 + MQ 削峰；DB 条件 UPDATE 最终护栏 + 定时对账修复 |
| 支付 + 账本 | 已验证的单事务写入 + `pg_advisory_xact_lock` 保证哈希链 |
| 退款 + 账本 + 库存 | Saga：退款成功写冲正账本事件，补偿任务释放/回滚预占 |
| 商品变更 → ES / pgvector | Outbox + `version` 幂等 upsert；支持全量重建与别名切流 |
| 超时关单 | RocketMQ 延迟消息 + XXL-Job 扫描兜底 |
| 缓存一致性 | 先 DB 后删缓存（延迟双删）+ Binlog/Outbox 异步刷新 + 热点本地缓存 |

---

## 7. 非功能性要求（验收口径）

| 维度 | 目标 |
| --- | --- |
| 正确性 | 零超卖、零重复扣款、金额以服务端重算为准、账本哈希链不可断 |
| 性能 | 常规下单 P99 < 300ms；秒杀入口返回 202 P99 < 50ms；商品详情缓存命中率 > 95% |
| 容量 | 先按单 SKU 热点秒杀压测出真实 QPS 与瓶颈；给出分片/单元化演进阈值 |
| 可用性 | AI/ES/推荐不可用时搜索降级为 PG 关键词检索与热门榜，交易主链不受影响 |
| 安全 | 全链路鉴权、越权校验、回调验签、防刷限流、PII 脱敏、审计留痕 |
| 可观测 | TraceId 贯穿；核心指标看板；库存/支付/渠道三方对账日报 |

---

## 8. Maven 模块与代码结构

沿用多模块结构，重新划分（第一阶段全部打进 `app` 启动）：

| Maven 模块 | 对应上下文 / 职责 |
| --- | --- |
| `hiera-common` | 金额、错误码、Snowflake ID、领域事件、通用 DTO |
| `hiera-platform` | Outbox Relay、限流、幂等、审计、TraceId、定时任务适配 |
| `hiera-iam` | 用户、地址、RBAC、认证 |
| `hiera-catalog` | 类目、品牌、SPU/SKU、索引同步事件 |
| `hiera-pricing` | 价格与价格快照 |
| `hiera-inventory` | 常规库存、预占、对账 |
| `hiera-promotion` | 优惠券、满减、秒杀活动配置 |
| `hiera-cart` | 购物车 |
| `hiera-checkout` | 结算算价与幂等令牌 |
| `hiera-order` | 订单状态机、超时关单 |
| `hiera-payment` | **复用现有 payment/ledger 核心**，接订单域 |
| `hiera-after-sales` | 退款、退货、冲正 |
| `hiera-fulfillment` | 发货、物流、结算 |
| `hiera-seckill` | 秒杀准入、Redis Lua、MQ 削峰（**独立启动入口**） |
| `hiera-search-ai` | Query 理解、混合召回、RRF、Rerank、评测 |
| `hiera-recommend` | 行为流、多路召回、排序、重排、A/B |
| `hiera-risk` | 风控规则与评分 |
| `hiera-notify` | 消息通知 |
| `hiera-admin` | 商家/运营后台 API |
| `hiera-integration` | MQ 消费者、ES/pgvector 投影、补偿任务 |
| `hiera-app` | 启动装配、配置 |

**何时触发架构演进（量化阈值）**：

| 信号 | 演进动作 |
| --- | --- |
| 单库订单表 > 2000 万行或写入持续 > 3000 TPS | 按 `user_id` 引入 ShardingSphere 分库分表 |
| 秒杀流量影响正常交易 | 秒杀服务独立库、独立 Redis、独立 MQ 集群 |
| 行为流 > 10 万事件/s | 引入 Kafka 承载推荐特征管道 |
| 多团队并行开发、发布互相阻塞 | 按 §4 限界上下文拆独立服务，上 Spring Cloud Gateway + gRPC |
| 单一地域故障需容灾 | 单元化（LDC）按 `user_id` 路由，异地多活 |

---

## 9. 分阶段落地路线

| 阶段 | 目标 | 可验收产出 |
| --- | --- | --- |
| **P0 骨架** | 清理旧 Agent/Mandate/Policy 业务代码，保留支付与账本；按 §8 建模块与 `docker-compose.yml` | 工程可启动，PG/Redis 联通，现有支付 smoke 通过 |
| **P1 交易闭环** | IAM + Catalog + Pricing + Inventory + Cart + Checkout + Order + Payment + AfterSales + Fulfillment | 完整「浏览→下单→支付→发货→退款」闭环 |
| **P2 高并发** | RocketMQ + Outbox + 秒杀独立服务 + Redis Lua + 延迟关单 + 风控 + 压测 | 压测报告（QPS / P99 / 零超卖） |
| **P3 AI 搜索** | ES 9 + pgvector(`bge-m3`) + Spring AI + RRF + `tiebreak` Rerank + 评测集 | AI 搜索可演示 + Recall/NDCG 指标 + 降级演练 |
| **P4 推荐** | 行为流 + 画像 + 多路召回 + 粗排/精排/重排 + A/B | 个性化推荐可演示 + CTR/CVR 对比 |
| **P5 运营与扩展** | 商家/运营后台、客服工单、数据看板、对账、可观测、分片/单元化预研 | 可运营系统 + 演进方案 |

---

## 10. 本地中间件与版本清单

| 中间件 | 安装方式 | 版本 / 备注 |
| --- | --- | --- |
| PostgreSQL 18 | 已运行 | `localhost:5432`，库 `hiera`，用户 `chenxuanjia`，无密码 |
| Redis 8 | 已运行 | `localhost:6379` |
| RocketMQ 5.x | Docker Compose（NameServer + Broker + Dashboard） | Java gRPC SDK `rocketmq-client-java:5.2.2` 或 starter `2.3.6` |
| Elasticsearch 9.x | Docker Compose（中文分词） | P3 引入 |
| Ollama | `brew install ollama` | `bge-m3`（1024 维）、`qwen` |
| rerank 服务 | `pip install tiebreak-rerank && tiebreak serve --ollama` | `127.0.0.1:11435/v1/rerank`，`qllama/bge-reranker-v2-m3` |
| pgvector | `CREATE EXTENSION vector;` | P3 引入，先确认本机 PG 是否编译该扩展 |
| MyBatis-Plus | Maven（需联网下载） | `mybatis-plus-spring-boot4-starter:3.5.19` + `mybatis-plus-jsqlparser` |

---

## 11. 参考来源

- [秒杀系统设计：库存、防超卖与高并发治理](https://bytedepth.cn/posts/seckill-system-design)
- [秒杀系统设计：库存、排队、限流与防超卖](https://king-of-water.cn/posts/flash-sale-system-design-inventory-queue-rate-limit-overselling/)
- [秒杀系统实战：Redis预扣与RocketMQ削峰](https://www.susan.net.cn/project/seckill/1.infro.html)
- [【系统架构设计】阿里巴巴架构：双十一的流量工程](https://quant67.com/posts/flash-sale-system-design-inventory-queue-rate-limit-overselling/)
- [单元化架构在字节跳动的落地实践](https://www.infoq.cn/article/ItqowHjhW23S5yhYYg5v)
- [阿里异地多活架构：库存单元化部署](https://developer.aliyun.com/article/1204416)
- [MyBatis-Plus Installation / Spring Boot 4](https://baomidou.com/en/getting-started/install/)
- [Apache RocketMQ 5.x SDK Version Guide](https://www.alibabacloud.com/help/en/apsaramq-for-rocketmq/cloud-message-queue-rocketmq-5-x-series/developer-reference/rocketmq-5-x-sdks/)
- [Ollama bge-m3](https://ollama.com/library/bge-m3) / [Ollama Reranking Issue #3368](https://github.com/ollama/ollama/issues/3368) / [tiebreak](https://github.com/zaidwhy/tiebreak)
- [Spring AI Hybrid Search and Reranking](https://www.abubakarsaifullah.com/blog/production-rag-spring-ai-hybrid-search-reranking)
