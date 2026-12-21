# HiEra

企业级 Agent 支付编排平台（Agentic Payment Orchestration）—— Agent 支付的授权与审计中枢。
技术栈：**JDK 25 LTS / Java 25** 后端 + **Vue 3** 前端，前后端分离。

## 文档

| 文档 | 说明 |
| --- | --- |
| [市场需求分析](docs/market-analysis.md) | 市场、竞品与机会 |
| [需求分析说明书](docs/requirements-spec.md) | 后端业务/系统需求（SRS） |
| [技术选型](docs/tech-stack.md) | 技术栈与中间件清单 |
| [前端需求文档](docs/frontend-requirements.md) | 前端需求与后端 REST 契约（新会话可直接使用） |

## 仓库结构

```text
HiEra/
├── docs/          设计与需求文档
├── backend/       JDK 25 + Spring Boot 多模块后端
├── frontend/      Vue 3 前端（见前端需求文档）
└── deploy/        部署（docker compose / helm）
```

## 后端快速开始

前置：JDK 25、Maven 3.9+。

```bash
cd backend
mvn -DskipTests package
java -jar hiera-app/target/hiera-app-0.1.0-SNAPSHOT.jar
# 应用监听 http://localhost:18880
```

运行测试：

```bash
cd backend && mvn test
```

本地 HTTP 冒烟测试（启动应用并验证支付/审批/账本流程）：

```bash
cd backend && ./scripts/smoke-test.sh
```

## 后端模块

| 模块 | 职责 |
| --- | --- |
| `hiera-common` | 金额、错误码、加密工具等公共类型 |
| `hiera-mandate` | 授权凭据模型、Ed25519 签名与验签 |
| `hiera-ledger` | 事件溯源账本（链式哈希防篡改） |
| `hiera-policy-engine` | 额度/白名单/审批阈值的策略决策 |
| `hiera-protocol-spi` | 支付协议适配 SPI（ServiceLoader） |
| `hiera-protocol-x402` | x402（HTTP 402）适配器 |
| `hiera-protocol-ap2` | AP2（签名 Mandate）适配器 |
| `hiera-agent-runtime` | Agent 会话与工具网关 |
| `hiera-approval` | 人工审批（HITL）任务与队列 |
| `hiera-orchestrator` | 支付生命周期编排 |
| `hiera-api` | REST API、配置、异常处理 |
| `hiera-app` | 可运行入口（Spring Boot） |

## 前端快速开始

见 [前端需求文档](docs/frontend-requirements.md)。概要：

```bash
cd frontend
pnpm install
pnpm dev   # 默认 http://localhost:3880，代理 /v1 到后端 18880
```
