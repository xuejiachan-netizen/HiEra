# 技术选型清单（Tech Stack）

> 项目：HiEra ｜ 角色：架构师视角
> 基线：JDK 25 LTS（Java 25）｜ 前端：Vue 3
> 版本核对日期：2026-12-11（版本随发布演进，落地时以官方 Release 为准）

---

## 0. 总览

```text
┌────────────────────────── 前端 (Vue 3) ──────────────────────────┐
│ Vue 3.5 · Vite · Pinia 4 · Vue Router 5 · Element Plus · ECharts   │
└──────────────────────────────┬────────────────────────────────────┘
                               │ REST / WebSocket / SSE
┌────────────────────────── 后端 (Java 25) ─────────────────────────┐
│ Spring Boot 4.2 (Framework 7.1, Java 25, 虚拟线程)                 │
│  编排引擎 · 授权引擎 · 协议适配 SPI · MCP 网关 · 审批流 · 账本       │
└──────────────────────────────┬────────────────────────────────────┘
        ┌──────────────────────┼───────────────────────┐
   PostgreSQL 18          Kafka 4.x              Redis 8
   (账本/业务数据)      (事件总线/审计流)     (缓存/幂等/限流)
        │
   MinIO/S3 (证据包) · Keycloak (OIDC) · OpenSearch (审计检索，可选)
```

---

## 1. 后端核心

| 类别 | 选型 | 版本基线 | 理由 |
| --- | --- | --- | --- |
| JDK | **GraalVM/Liberica 或 Temurin JDK 25 (LTS)** | 25 | LTS，支持到 2033；虚拟线程、结构化并发、Scoped Values |
| 语言级特性 | Java 25 | - | 虚拟线程、Scoped Values(506)、Stream Gatherers(485)、KDF(510)、抗量子签名(497/496) |
| Web 框架 | **Spring Boot** | 4.2.x（Framework 7.1） | 官方支持 Java 25；4.2 需要 Java 17+，兼容到 Java 27 |
| 构建工具 | **Maven**（多模块）或 Gradle 9 | Maven 3.9+ / Gradle 9 | 团队熟悉度优先；推荐 Maven 多模块 |
| API 风格 | REST + OpenAPI 3 | - | 契约稳定、SDK 友好；WebSocket/SSE 做实时推送 |
| API 文档 | **springdoc-openapi** | 2.x+ | 生成 OpenAPI 并联动 Swagger UI |
| 参数校验 | Jakarta Validation (Hibernate Validator) | - | 请求校验 |
| 映射 | **MapStruct** | 1.6+ | 编译期生成，零反射 |
| JSON | **Jackson 3**（Spring Boot 4 默认） | 3.x | 与 Boot 4 对齐 |
| 日志 | SLF4J + **Logback** + 结构化 JSON | - | 便于采集 |
| 代码质量 | **Spotless + Checkstyle + Error Prone/SpotBugs + SonarQube** | - | 静态检查与门禁 |

### 1.1 Java 25 特性的架构用法

| 特性 | 用在哪 |
| --- | --- |
| 虚拟线程 | Agent 会话、工具调用、PSP 调用等 IO 密集任务 |
| 结构化并发（预览） | 一次支付请求并行调用"风控 + 额度 + 协议适配"，失败整体取消 |
| Scoped Values | 租户、TraceId、审批上下文的透传 |
| Stream Gatherers | 流式 LLM 输出、事件流处理 |
| KDF / 抗量子签名 | Mandate 签名、密钥派生，预留迁移 |
| 紧凑对象头 | 大量小对象（事件、审计记录）内存优化 |

---

## 2. 持久化与数据

| 类别 | 选型 | 理由 |
| --- | --- | --- |
| 主库 | **PostgreSQL 18** | 事务、JSONB、分区；账本与业务数据 |
| ORM | **Spring Data JDBC**（首选）或 JPA (Hibernate 7) | 账本以事件写为主，推荐 JDBC；业务表可 JPA |
| 迁移 | **Flyway** | 版本化 schema |
| 缓存 | **Redis 8** | 幂等键、限流、会话缓存、分布式锁（Redisson） |
| 消息 | **Apache Kafka 4.x (KRaft)** | 支付事件、审计事件、异步对账 |
| 对象存储 | **MinIO**（自托管）/ S3 | 审计证据包、导出文件 |
| 检索（可选） | **OpenSearch** | 海量审计日志检索 |
| 数据校验 | 账本链式哈希（SHA-256/SHA-3）+ 可选 Merkle 根 | 防篡改 |

**数据分区建议**：`ledger_event` 按月分区；`payment_request` 按租户 + 时间索引。

---

## 3. 安全与身份

| 类别 | 选型 | 理由 |
| --- | --- | --- |
| 认证/授权 | **Spring Security 7** + OAuth2 Resource Server | JWT 校验、RBAC |
| 身份提供 | **Keycloak**（自托管）/ 企业 OIDC | Agent 与用户双主体 |
| Agent 凭证 | OAuth2 Client Credentials + mTLS（可选） | Agent 独立身份 |
| 密钥管理 | **HashiCorp Vault** / 云 KMS / HSM | 支付密钥、Mandate 签名密钥 |
| 签名 | Ed25519 / ECDSA P-256，预留 ML-DSA (JEP 497) | 向后量子迁移 |
| 依赖扫描 | OWASP Dependency-Check + Trivy | SCA/容器扫描 |
| 密钥扫描 | Gitleaks | 防泄露 |
| 审计 | 账本事件 + 操作日志（不可变） | 合规要求 |

---

## 4. 中间件与基础设施

| 类别 | 选型 | 说明 |
| --- | --- | --- |
| 容器 | Docker + **Kubernetes** | 自托管与 SaaS 双形态 |
| 包管理/部署 | **Helm** + Kustomize | 参数化部署 |
| 网关/入口 | **Spring Cloud Gateway** 或 Kubernetes Ingress (NGINX) | 统一入口、限流、鉴权 |
| 服务通信 | REST + Kafka；可选 gRPC | 先单体/模块化，后按需拆分 |
| 配置中心 | Spring Cloud Config / K8s ConfigMap | 环境隔离 |
| 服务发现 | K8s Service | 无需额外注册中心 |
| 工作流 | **自定义状态机**（事件驱动）或 Camunda 8（可选） | 审批流 MVP 先用状态机，复杂后评估 |
| 定时任务 | Spring Scheduling / Quartz（集群） | 对账、过期清理 |
| 分布式锁 | Redisson | 幂等与单例任务 |
| 限流 | Bucket4j + Redis | 租户/Agent 级限流 |

---

## 5. 可观测性与运维

| 类别 | 选型 | 说明 |
| --- | --- | --- |
| 指标/Trace/日志 | **OpenTelemetry**（Spring Boot 4.2 支持语义约定） | 统一采集 |
| 指标存储 | **Prometheus** + Grafana | 仪表盘 |
| 日志 | Loki / ELK | 聚合 |
| Trace 存储 | Tempo / Jaeger | 支付链路追踪 |
| JVM 剖析 | **JDK Flight Recorder (JFR)** | Java 25 增强 |
| 告警 | Alertmanager + 企业微信/Slack Webhook | 失败率、额度、异常 Agent |
| 健康检查 | Spring Boot Actuator | K8s Probe |

---

## 6. 前端（Vue 3）

| 类别 | 选型 | 版本基线 | 理由 |
| --- | --- | --- | --- |
| 框架 | **Vue 3** | 3.5.x（最新 3.5.47） | Composition API + `<script setup>` |
| 构建 | **Vite** | 8.x | 快速 HMR，Rolldown |
| 语言 | **TypeScript** | 5.9+ | 类型安全 |
| 路由 | **Vue Router** | 5.x | 官方路由 |
| 状态 | **Pinia** | 4.x（需同时安装 `@vue/devtools-api` 8.x） | 官方状态管理，Pinia 4 为 ESM-only |
| UI 组件库 | **Element Plus** | 2.x | 企业级后台组件齐全 |
| 图标 | `@element-plus/icons-vue` / Lucide | - | - |
| 图表 | **ECharts**（vue-echarts） | 6.x | 仪表盘、趋势图 |
| HTTP | **Axios** | 1.x | 拦截器、`Idempotency-Key` 注入 |
| 实时 | 原生 WebSocket + SSE | - | 审批通知、支付状态
| 表单校验 | VeeValidate + Zod / Element Plus 表单规则 | - | 策略配置校验 |
| 富文本/Markdown | markdown-it（仅展示） | - | 文档、审计备注 |
| 日期 | dayjs | - | 轻量 |
| CSS | UnoCSS 或 Tailwind CSS | - | 原子化，统一风格 |
| 代码规范 | ESLint 9 + Prettier + Stylelint | - | 统一格式 |
| 测试 | **Vitest** + Vue Test Utils；**Playwright**（E2E） | - | 单元 + 端到端 |
| 包管理 | **pnpm** | - | 节省磁盘、锁文件稳定 |

**前端页面范围（对应 SRS）**：登录/权限、Agent 管理、策略配置编辑器、审批工作台、支付详情与全链路轨迹、账本检索与导出、仪表盘、租户/用户/RBAC、API Key 管理。

---

## 7. Agent 与协议层

| 类别 | 选型 | 说明 |
| --- | --- | --- |
| 工具接入 | **MCP**（Model Context Protocol）Java SDK | Agent 工具网关 |
| Agent 协作 | **A2A**（Agent2Agent） | 跨 Agent 委托（P2） |
| Agent 框架 | **Spring AI** / LangChain4j（按需） | 可选，MVP 可自研轻量运行时 |
| LLM 接入 | OpenAI 兼容接口 + 国内模型（可插拔） | 抽象 Provider 接口 |
| 协议适配 | 自研 SPI：x402 / AP2 / ACP / MPP | 插件化，首批 x402 + AP2 |
| PSP 沙箱 | **Stripe** / Adyen Sandbox | 清算外包 |

---

## 8. 测试与质量

| 类别 | 选型 |
| --- | --- |
| 单元测试 | JUnit 5 + AssertJ + Mockito |
| 集成测试 | **Testcontainers**（PostgreSQL/Kafka/Redis）+ Spring Boot Test |
| 契约测试 | Spring Cloud Contract 或 Pact |
| 性能测试 | **Gatling**（Java DSL）或 k6 |
| 安全测试 | OWASP ZAP + Semgrep |
| 前端测试 | Vitest + Playwright |
| CI/CD | **GitHub Actions** / GitLab CI + Docker + Helm |
| 覆盖率 | JaCoCo（后端）、Istanbul/v8（前端） |

---

## 9. 推荐仓库结构（Monorepo 多模块）

```text
HiEra/
├── docs/                        # 市场分析、需求、架构、ADR
├── backend/
│   ├── pom.xml                  # 聚合父 POM
│   ├── hiera-bom/               # 依赖版本管理
│   ├── hiera-common/            # 公共模型、异常、工具
│   ├── hiera-ledger/            # 事件溯源账本
│   ├── hiera-mandate/           # Mandate 模型与验签
│   ├── hiera-policy-engine/     # 策略 DSL 与决策
│   ├── hiera-protocol-spi/      # 协议适配 SPI
│   ├── hiera-protocol-x402/     # x402 适配
│   ├── hiera-protocol-ap2/      # AP2 适配
│   ├── hiera-agent-runtime/     # Agent 运行时、MCP 网关
│   ├── hiera-approval/          # HITL 审批流
│   ├── hiera-orchestrator/      # 编排引擎
│   ├── hiera-api/              # REST API、鉴权、租户
│   └── hiera-app/              # 可运行入口（BFF、装配）
├── frontend/
│   ├── package.json
│   └── src/
│       ├── api/                # Axios 封装
│       ├── stores/             # Pinia
│       ├── views/              # 页面
│       ├── components/         # 通用组件
│       └── router/
├── sdk/java/                    # 对外 Java Agent SDK
├── deploy/
│   ├── docker/
│   ├── helm/
│   └── compose/                # 本地一键启动
└── .github/workflows/
```

> 架构演进策略：**模块化单体（Modular Monolith）起步**，用 Maven 模块隔离边界，后续可按 Kafka 事件拆分服务。

---

## 10. 本地开发环境（docker compose 建议）

- PostgreSQL 18、Redis 8、Kafka 4.x（KRaft 单节点）、Keycloak、MinIO、OpenSearch（可选）、Mailpit（邮件测试）。
- 后端：`./mvnw spring-boot:run`；前端：`pnpm dev`。

---

## 11. 关键决策记录（ADR 摘要）

| ADR | 决策 | 状态 |
| --- | --- | --- |
| ADR-001 | 采用 JDK 25 LTS + Spring Boot 4.2 | 接受 |
| ADR-002 | 模块化单体优先，Kafka 解耦 | 接受 |
| ADR-003 | 账本用事件溯源 + 链式哈希 | 接受 |
| ADR-004 | 协议适配用 SPI 插件化 | 接受 |
| ADR-005 | 前端 Vue 3 + Vite + Pinia + Element Plus | 接受 |
| ADR-006 | 清算外包给持牌 PSP，不自建 | 接受 |
| ADR-007 | 是否引入 Camunda 做审批流 | 待定（MVP 状态机） |

---

## 12. 版本一览（速查）

```text
Java 25 LTS · Spring Boot 4.2.x · Spring Framework 7.1 · Spring Security 7.2
PostgreSQL 18 · Kafka 4.x · Redis 8 · Keycloak · MinIO · OpenSearch(可选)
Vue 3.5.x · Vite 8.x · Pinia 4.x · Vue Router 5.x · TypeScript 5.9 · Element Plus 2.x · ECharts 6.x
```

> 注：所有版本号均为 2026-12-11 核对结果；请以各项目官方 Release 页面为准，并在依赖中锁定版本（BOM / lockfile）。
