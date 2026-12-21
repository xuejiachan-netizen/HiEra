---

## name: hiera-skill-authoring
description: HiEra Skill 编写与维护规范。在新增、修改、审查 .agents/skills 或 .cursor/skills 下的 Agent Skill，或讨论如何让 AI 更好遵守项目约定时使用。

# HiEra Skill 编写与维护

## 何时使用

- 新增或修改项目级 Skill；
- 审计 Skill 是否会被自动触发；
- 把反复出现的开发流程沉淀成 Skill；
- 处理 Skill 过长、触发不准、规则冲突。

## 目录与格式

项目级 Skill 放在：

```text
.agents/skills/<skill-name>/SKILL.md
```

也可兼容：

```text
.cursor/skills/<skill-name>/SKILL.md
```

优先使用 `.agents/skills/`。目录名必须等于 frontmatter 的 `name`。

最小格式：

```markdown
---
name: my-skill
description: 说明做什么，以及在什么任务/触发词下使用。
---

# My Skill

具体步骤。
```

可选字段：

- `paths`：glob 列表，限定适用文件；
- `disable-model-invocation: true`：只允许 `/my-skill` 显式调用；
- `icon`、`color`、`metadata`。

开放标准还允许 `license`、`compatibility`、`allowed-tools`。旧字段 `globs` 应改用 `paths`。

## 命名规则

- 小写字母、数字、连字符；
- 不以连字符开头或结尾；
- 不使用连续连字符；
- 目录名与 `name` 完全一致；
- 名称应表达具体任务，不用 `helper`、`general` 这类泛化词。



## description 规则

description 决定模型是否会自动激活 Skill。必须写清两点：

1. **做什么**；
2. **什么时候使用**（触发场景、关键词）。

好的例子：

```text
HiEra 支付流程排障。在支付提交失败、状态卡住、幂等异常、策略拒绝、审批未触发、协议不支持、前端报 4xx/5xx 时使用。
```

不好的例子：

```text
Helps with payments.
```



## 内容组织

采用渐进式披露：

- 启动/发现阶段只看 frontmatter 的 name + description；
- 匹配后才加载完整 `SKILL.md`；
- 执行时才读取 `references/` 或执行 `scripts/`。

推荐结构：

```text
skill-name/
├── SKILL.md
├── references/
│   ├── detailed-rules.md
│   └── examples.md
├── scripts/
└── assets/
```

限制：

- `SKILL.md` 建议不超过 500 行；
- 细节移到 `references/`，引用只往下一层，不建深链；
- 脚本要自包含并给出清晰错误；
- 不要在 Skill 中塞完整需求文档，改为引用路径。



## 本项目 Skill 地图


| Skill                    | 用途                   |
| ------------------------ | -------------------- |
| `hiera-project-guide`    | 总览、事实来源、硬约束、MVP 现状   |
| `hiera-backend-feature`  | Java 领域、编排、REST、装配开发 |
| `hiera-frontend-feature` | Vue 页面、组件、API、类型、权限  |
| `hiera-contract-sync`    | 前后端 DTO/枚举/错误码同步     |
| `hiera-payment-debug`    | 支付链路排障               |
| `hiera-ledger-audit`     | 账本链、事件与审计            |
| `hiera-policy-mandate`   | 策略与 Mandate 授权       |
| `hiera-infra-migration`  | 持久化、中间件、认证、部署        |
| `hiera-test-verify`      | 测试命令与验收口径            |
| `hiera-skill-authoring`  | Skill 自身维护           |




## 编写流程

1. 判断这个流程是否反复出现，且需要项目特定知识。
2. 选择已有 Skill 扩展还是新建；优先避免重叠。
3. 写一个准确的 `description`。
4. 正文只写可执行规则、检查清单和事实来源。
5. 明确“当前事实”与“规划目标”的区别。
6. 加入验证命令与输出要求。
7. 用真实任务测试：看是否自动触发、内容是否足够、是否占用过多上下文。



## 常见反模式

- 把 Skill 写成泛泛的角色提示词；
- description 太短，导致永不自动触发；
- 多个 Skill 对同一任务给出冲突指令；
- 把已知 MVP 缺口写成已经完成；
- 把需求文档原文整体复制进 Skill；
- 在 Skill 中要求运行实际不存在的 lint/E2E 命令；
- 修改代码后不更新对应 Skill。



## 校验清单

- [ ] `name` 与目录名一致且格式合法。
- [ ] `description` 包含“做什么 + 何时用”。
- [ ] `paths` 与适用范围一致。
- [ ] 正文不超过约 500 行。
- [ ] 所有引用的文件路径真实存在。
- [ ] 命令真实可用；不可用命令被明确标注。
- [ ] 与相关 Skill 无冲突。
- [ ] 已用真实任务验证触发与执行效果。