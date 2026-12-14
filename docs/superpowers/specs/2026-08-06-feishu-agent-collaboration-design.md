# 飞书多 Agent 协作服务设计

## 1. 目标与边界

建设一个独立的 Java 协作服务，作为飞书自建应用、Lead Agent、领域 Agent 和本地四个代码仓库之间的协调中枢。

使用者在飞书通过消息卡片提交并审批需求。Lead Agent 完成分析、设计与拆分；领域 Agent 在隔离的 Git worktree 中开发；Reviewer 与 QA 独立审查和验证；使用者最终在本地检查变更并手动提交代码。

第一期不自动执行 `git commit`、`git push`、云效工作项同步、生产部署或敏感数据操作。

## 2. 项目与责任边界

| Agent | 仓库 | 责任范围 |
| --- | --- | --- |
| Lead Agent | 全部 | 需求澄清、影响分析、设计、拆分、依赖协调、交付汇总 |
| Legacy Agent | `/Users/young/idea/ls/healthTracker` | 登录、注册、用户、会员、苹果支付、微信支付、支付宝支付、AppsFlyer、Adjust、广告归因 |
| Platform Agent | `/Users/young/idea/ls-ai/ls-ai-master` | Gateway、鉴权、Nacos、Redis、RocketMQ、Spring Cloud、服务治理与可观测性 |
| AI Agent | `/Users/young/idea/ls-ai/ls-ai-master` | Prompt、模型适配、GPT、豆包、Claude、SSE、流式响应、RAG、会话能力 |
| Operation Backend Agent | `/Users/young/idea/ls-ai/ls-ai-server` | 运营用户、订单、对账、财务等核心业务 |
| Advertising Agent | `/Users/young/idea/ls-ai/ls-ai-server` | 巨量、Facebook、TikTok 等广告消耗、报表与数据对接 |
| Data Agent | `/Users/young/idea/ls-ai/ls-ai-server` | 埋点、指标口径、分析任务与数据质量 |
| Admin Frontend Agent | `/Users/young/idea/ls-ai/ls-ai-admin` | 运营后台页面、接口联调、权限与交互 |
| Reviewer Agent | 按任务派发 | 代码审查、接口契约、风险检查 |
| QA Agent | 按任务派发 | 验收用例、回归范围、测试验证 |

Reviewer Agent 和 QA Agent 不常驻绑定仓库，只接收当前任务的设计、变更、测试证据与风险清单。

## 3. 总体架构

```mermaid
flowchart LR
    F[飞书自建应用] --> S[Agent 协作服务]
    S --> M[MySQL：任务、审批、记忆、审计]
    S --> R[Redis：心跳、锁、短期上下文]
    S --> L[Lead Agent]
    L --> E[领域执行 Agent]
    E --> W[对应仓库的独立 Git worktree]
    E --> V[Reviewer / QA]
    S --> F
```

协作服务建议采用 Spring Boot 3、Java 17、MyBatis-Plus、MySQL、Redis，并通过适配器封装飞书事件、飞书卡片和模型执行能力。

## 4. 服务模块

| 模块 | 职责 |
| --- | --- |
| `feishu-adapter` | 飞书事件订阅、卡片回调、卡片渲染、验签、幂等 |
| `task-domain` | 需求、任务、审批、依赖和状态机 |
| `agent-orchestrator` | Lead 编排、上下文组装、Agent 调用、超时与重试 |
| `memory-center` | 长期记忆、检索、候选记忆审核、脱敏 |
| `workspace-executor` | worktree 创建、分支检查、命令白名单、变更摘要 |
| `review-qa` | 审查清单、测试结果与验收记录 |
| `notification` | 进度事件、飞书卡片更新、催办、阻塞升级 |
| `audit-security` | 权限、操作审计、密钥引用与敏感信息过滤 |

## 5. 上下文隔离与长期记忆

每次调用 Agent 时，只注入以下内容：固定职责、该 Agent 的专属长期记忆、当前父子任务、已批准设计、相关仓库摘要和最近任务事件。不得注入其他领域 Agent 的无关历史对话。

长期记忆分为四层：

1. Agent Profile：职责、允许仓库、技术规范、禁止行为。
2. Domain Memory：业务术语、接口契约、数据结构摘要、领域规则和常见风险。
3. Project Memory：模块地图、启动方式、测试命令、架构决策和已知问题。
4. Task Memory：需求、拆分、设计、变更、测试和审查结论。

任务结束后，Lead 或 Reviewer 将可复用结论写为候选记忆；审批后才升级为长期记忆。每条记忆必须记录范围、来源、置信状态和版本。用户隐私、密钥、支付原文、广告平台令牌不得写入普通记忆，只可保存脱敏摘要和安全引用。

MySQL 是长期事实来源；Redis 仅保存在线心跳、任务锁、短期上下文、卡片幂等键和调度所需临时状态。

## 6. 数据模型

| 表 | 用途 |
| --- | --- |
| `agent_profile` | Agent 身份、职责、允许仓库、模型配置、状态 |
| `project_repository` | 仓库、本地路径、远程地址、默认分支、构建命令 |
| `requirement` | 飞书提交的原始需求 |
| `task` | 父子任务、负责人、仓库、分支、状态、优先级、验收标准 |
| `task_dependency` | 任务依赖与阻塞关系 |
| `task_event` | 进度、心跳、审批、失败、命令和关键动作事件 |
| `approval_record` | 设计、任务拆分与验收的审批记录 |
| `agent_memory` | 已审批长期记忆 |
| `memory_candidate` | 等待审核的候选记忆 |
| `workspace_session` | worktree 路径、任务分支、基准提交和工作区状态 |
| `review_record` | 审查记录与结论 |
| `qa_record` | 测试命令、结果和回归范围 |
| `feishu_card_instance` | 飞书消息、卡片版本与幂等信息 |

## 7. 飞书卡片与审批

| 卡片 | 内容 | 操作 |
| --- | --- | --- |
| 需求卡片 | 原始需求、影响范围、设计摘要 | 批准设计、退回补充、取消 |
| 拆分卡片 | 父子任务、负责人、仓库、依赖、验收标准 | 批准分配、调整分配 |
| 进度卡片 | 状态、进度、最后心跳、worktree、阻塞项、最新产物 | 查看详情、催办、暂停、升级给 Lead |
| 交付卡片 | 变更摘要、审查结论、测试结果、风险、回滚建议 | 通过验收、退回修改 |

所有卡片回调必须做飞书签名校验与幂等控制。审批通过后，交付任务只能变为“待使用者手动提交”，不能自动提交或推送代码。

## 8. 任务状态机与 Agent 输出

状态固定为：`待分析`、`待使用者确认设计`、`待分配`、`开发中`、`待审查`、`待测试`、`待使用者验收`、`已交付`、`已阻塞`。

Agent 必须返回结构化进度信息，包括任务摘要、进度、状态、变更文件、已执行命令、测试结果、阻塞项、审查重点和候选长期记忆；禁止仅以自由文本声称“完成”。

执行 Agent 定期上报心跳。超时后任务标记为“疑似阻塞”并通知 Lead，不能自动标记为完成。

## 9. Git 工作区和安全控制

每个执行任务在对应仓库创建独立 worktree 和任务分支。执行 Agent 只能在自己拥有的 worktree 中修改，禁止直接修改 `master`，禁止接触其他任务的 worktree 和既有本地改动。

`workspace-executor` 必须限制仓库根目录，采用命令白名单；默认禁止 `git commit`、`git push`、`git reset`、`git clean`、删除命令和生产环境操作。所有命令、改动摘要、审批和审查结论进入审计日志。

飞书权限分为需求提交者、审批人和只读观察者；只有指定审批人可批准设计、任务分配和最终验收。云效访问凭据、模型密钥与第三方密钥只保存为安全引用，不得出现在记忆、日志或飞书卡片中。

## 10. 端到端流程

```mermaid
sequenceDiagram
    participant U as 使用者
    participant F as 飞书机器人
    participant S as 协作服务
    participant L as Lead
    participant E as 执行 Agent
    participant R as Reviewer / QA
    participant G as Git worktree

    U->>F: 提交需求
    F->>S: 事件回调
    S->>L: 注入专属上下文并分析
    L->>S: 返回设计、影响范围和候选拆分
    S->>F: 发送设计审批卡片
    U->>F: 批准设计和任务分配
    S->>G: 创建任务 worktree
    S->>E: 注入任务上下文和领域记忆
    E->>G: 开发、测试和持续上报
    S->>F: 更新进度卡片
    E->>S: 提交审查证据
    S->>R: 注入设计、变更和测试证据
    R->>S: 返回审查与测试结论
    S->>F: 发送交付验收卡片
    U->>F: 通过验收
    S->>S: 审核并沉淀候选长期记忆
    S->>F: 标记待使用者手动提交
```

## 11. 分期范围

第一期实现飞书五类卡片、Java 协作服务、固定角色、四仓库路径配置、Git worktree 隔离、MySQL 长期记忆、Redis 短期状态与心跳、手动审批和手动提交。

第二期实现云效工作项和流水线双向同步、语义或向量记忆检索、统一看板、风险识别、定时催办、多模型路由、成本统计与故障降级。
