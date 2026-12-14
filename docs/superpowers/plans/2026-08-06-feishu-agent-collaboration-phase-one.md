# 飞书多 Agent 协作服务第一期 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 构建一个可由飞书消息卡片驱动的 Java 协作服务，协调 Lead、领域 Agent、长期记忆、任务审批和四个本地仓库的隔离 worktree。

**Architecture:** 使用单个 Spring Boot 3 模块化单体，模块间通过明确的应用服务接口通信。MySQL 保存任务、审批、审计和长期记忆；Redis 保存任务锁、心跳、幂等键和短期上下文。飞书和模型调用均位于适配器层，核心领域不依赖具体平台。

**Tech Stack:** Java 17、Spring Boot 3、Spring Web、Validation、Spring Data Redis、MyBatis-Plus、MySQL 8、Flyway、JUnit 5、Mockito、Testcontainers、Maven。

## Global Constraints

- 所有新增 Java 类、字段、Controller 和 Service 公开方法必须使用清晰的中文 Javadoc；一行只写一个字段、注解、语句或控制分支。
- 仅 Java 17；Controller 返回统一 `ApiResponse`；业务规则放在 Service，Mapper 不承载业务判断。
- 所有数据库变更使用 Flyway；MySQL 是长期事实来源，Redis 只保存短期与调度状态。
- Agent 仅能访问其授权仓库和本任务 worktree；默认禁止提交、推送、重置、清理、删除及生产操作。
- 飞书回调必须验签、幂等；卡片不输出密钥、令牌、支付原文和用户隐私数据。
- 本项目及四个业务仓库中的既有修改必须保留；本计划的实施过程不得执行 `git add`、`git commit` 或 `git push`。

---

## 文件结构

```text
pom.xml
src/main/java/com/laisi/bridge/
├── BridgeApplication.java
├── common/ApiResponse.java
├── common/BusinessException.java
├── config/BridgeProperties.java
├── task/
│   ├── Task.java
│   ├── TaskStatus.java
│   ├── TaskService.java
│   ├── TaskController.java
│   └── TaskMapper.java
├── approval/
│   ├── ApprovalAction.java
│   ├── ApprovalService.java
│   └── ApprovalRecord.java
├── memory/
│   ├── MemoryScope.java
│   ├── AgentMemory.java
│   ├── MemoryService.java
│   └── MemoryCandidate.java
├── workspace/
│   ├── WorkspaceService.java
│   └── SafeCommandRunner.java
├── orchestration/
│   ├── AgentProfile.java
│   ├── AgentContext.java
│   ├── AgentExecutor.java
│   └── OrchestrationService.java
├── feishu/
│   ├── FeishuCallbackController.java
│   ├── FeishuSignatureVerifier.java
│   └── TaskCardFactory.java
└── audit/AuditEventService.java
src/main/resources/
├── application.yml
└── db/migration/
    ├── V1__initial_schema.sql
    ├── V2__task_and_event_schema.sql
    ├── V3__approval_and_audit_schema.sql
    ├── V4__memory_schema.sql
    ├── V5__workspace_session_schema.sql
    └── V6__feishu_card_schema.sql
src/test/java/com/laisi/bridge/
├── task/TaskServiceTest.java
├── approval/ApprovalServiceTest.java
├── memory/MemoryServiceTest.java
├── workspace/SafeCommandRunnerTest.java
├── orchestration/OrchestrationServiceTest.java
└── feishu/FeishuCallbackControllerTest.java
```

## Task 1: 初始化服务、配置与四仓库种子数据

**Files:**
- Create: `pom.xml`
- Create: `src/main/java/com/laisi/bridge/BridgeApplication.java`
- Create: `src/main/java/com/laisi/bridge/common/ApiResponse.java`
- Create: `src/main/java/com/laisi/bridge/common/BusinessException.java`
- Create: `src/main/java/com/laisi/bridge/config/BridgeProperties.java`
- Create: `src/main/resources/application.yml`
- Create: `src/main/resources/db/migration/V1__initial_schema.sql`
- Test: `src/test/java/com/laisi/bridge/BridgeApplicationTest.java`

**Interfaces:**
- Produces: `BridgeProperties#getRepositories()`，供 `WorkspaceService` 校验仓库；`BridgeApplication`，供所有测试启动上下文。

- [ ] **Step 1: 写出会失败的配置绑定测试。**

```java
@SpringBootTest(properties = {
    "bridge.repositories[0].id=legacy",
    "bridge.repositories[0].local-path=/Users/young/idea/ls/healthTracker"
})
class BridgeApplicationTest {
    @Autowired
    private BridgeProperties bridgeProperties;

    @Test
    void 应绑定仓库配置() {
        assertThat(bridgeProperties.getRepositories()).hasSize(1);
        assertThat(bridgeProperties.getRepositories().get(0).getId()).isEqualTo("legacy");
    }
}
```

- [ ] **Step 2: 运行测试确认失败。**

Run: `mvn -Dtest=BridgeApplicationTest test`

Expected: FAIL，因为 `BridgeProperties` 与 Maven 依赖尚不存在。

- [ ] **Step 3: 创建 Maven 工程和最小配置绑定实现。**

```java
@ConfigurationProperties(prefix = "bridge")
public class BridgeProperties {

    /** 允许协作服务管理的代码仓库。 */
    private List<RepositoryProperties> repositories = new ArrayList<>();

    /** 返回仓库配置。 */
    public List<RepositoryProperties> getRepositories() {
        return repositories;
    }
}
```

在 `application.yml` 中配置 `legacy`、`ai-master`、`operation-server`、`operation-admin` 四条本地绝对路径，并在初始迁移中创建 `project_repository` 和 `agent_profile` 表及唯一索引。

- [ ] **Step 4: 运行测试确认通过。**

Run: `mvn -Dtest=BridgeApplicationTest test`

Expected: PASS。

- [ ] **Step 5: 检查工程文件，不提交代码。**

Run: `find src/main src/test -type f | sort`

Expected: 输出本任务创建的启动类、配置类、迁移脚本和测试类；不执行暂存、提交或推送。

## Task 2: 实现任务领域、状态机与事件流

**Files:**
- Create: `src/main/java/com/laisi/bridge/task/TaskStatus.java`
- Create: `src/main/java/com/laisi/bridge/task/Task.java`
- Create: `src/main/java/com/laisi/bridge/task/TaskService.java`
- Create: `src/main/java/com/laisi/bridge/task/TaskController.java`
- Create: `src/main/java/com/laisi/bridge/task/TaskMapper.java`
- Create: `src/main/java/com/laisi/bridge/task/TaskEvent.java`
- Create: `src/main/java/com/laisi/bridge/task/TaskEventService.java`
- Create: `src/main/resources/db/migration/V2__task_and_event_schema.sql`
- Test: `src/test/java/com/laisi/bridge/task/TaskServiceTest.java`

**Interfaces:**
- Consumes: `project_repository.id`。
- Produces: `TaskService#create(CreateTaskCommand)`、`TaskService#transition(Long, TaskStatus, String)` 和 `TaskEventService#append(Long, String, String)`。

- [ ] **Step 1: 编写非法状态流转的失败测试。**

```java
@Test
void 未经设计审批不得从待分析直接进入开发中() {
    Long taskId = taskService.create(new CreateTaskCommand("导出报表", "operation-server", "operation-backend"));

    assertThatThrownBy(() -> taskService.transition(taskId, TaskStatus.DEVELOPING, "开始开发"))
        .isInstanceOf(BusinessException.class)
        .hasMessageContaining("不允许");
}
```

- [ ] **Step 2: 运行测试确认失败。**

Run: `mvn -Dtest=TaskServiceTest test`

Expected: FAIL，因为任务状态机尚未实现。

- [ ] **Step 3: 实现枚举、状态转换表与事件落库。**

```java
public enum TaskStatus {
    ANALYZING,
    WAITING_DESIGN_APPROVAL,
    WAITING_ASSIGNMENT,
    DEVELOPING,
    WAITING_REVIEW,
    WAITING_QA,
    WAITING_ACCEPTANCE,
    DELIVERED,
    BLOCKED
}
```

在 `V2__task_and_event_schema.sql` 中创建 `task` 和 `task_event` 表。`task` 保存父任务、仓库、负责人、状态、验收标准和分支；`task_event` 保存状态变更、心跳、阻塞和测试事件。`TaskService` 用显式转换映射拒绝跳跃状态，并在每次成功转换后追加事件。`TaskController` 使用 `ApiResponse` 暴露任务创建和查询接口。

- [ ] **Step 4: 运行领域测试。**

Run: `mvn -Dtest=TaskServiceTest test`

Expected: PASS，且事件数量随任务创建和状态变化递增。

- [ ] **Step 5: 检查迁移脚本和编译结果，不提交代码。**

Run: `mvn -DskipTests compile && find src/main/resources/db/migration -type f`

Expected: 编译通过且输出迁移脚本；不执行暂存、提交或推送。

## Task 3: 实现审批闸门与审计记录

**Files:**
- Create: `src/main/java/com/laisi/bridge/approval/ApprovalAction.java`
- Create: `src/main/java/com/laisi/bridge/approval/ApprovalRecord.java`
- Create: `src/main/java/com/laisi/bridge/approval/ApprovalService.java`
- Create: `src/main/java/com/laisi/bridge/audit/AuditEventService.java`
- Create: `src/main/resources/db/migration/V3__approval_and_audit_schema.sql`
- Test: `src/test/java/com/laisi/bridge/approval/ApprovalServiceTest.java`

**Interfaces:**
- Consumes: `TaskService#transition`。
- Produces: `ApprovalService#approve(ApprovalCommand)`，仅接受 `DESIGN_APPROVED`、`ASSIGNMENT_APPROVED`、`ACCEPTANCE_APPROVED` 和 `RETURNED`。

- [ ] **Step 1: 写出非审批人点击批准的失败测试。**

```java
@Test
void 非审批人不得批准设计() {
    ApprovalCommand command = new ApprovalCommand(taskId, "DESIGN_APPROVED", "open-id-observer", "request-1");

    assertThatThrownBy(() -> approvalService.approve(command))
        .isInstanceOf(BusinessException.class)
        .hasMessageContaining("审批权限");
}
```

- [ ] **Step 2: 运行测试确认失败。**

Run: `mvn -Dtest=ApprovalServiceTest test`

Expected: FAIL，因为审批人校验与审批记录尚不存在。

- [ ] **Step 3: 实现审批动作、幂等约束和审计。**

```java
public record ApprovalCommand(
    Long taskId,
    String action,
    String operatorOpenId,
    String idempotencyKey
) {
}
```

在 `V3__approval_and_audit_schema.sql` 中创建 `approval_record` 和 `audit_event` 表，并为 `approval_record.idempotency_key` 增加唯一索引。批准设计只允许 `WAITING_DESIGN_APPROVAL -> WAITING_ASSIGNMENT`；批准分配只允许 `WAITING_ASSIGNMENT -> DEVELOPING`；最终验收只允许 `WAITING_ACCEPTANCE -> DELIVERED`。每次操作调用 `AuditEventService` 记录操作者、动作、任务和时间。

- [ ] **Step 4: 运行审批测试。**

Run: `mvn -Dtest=ApprovalServiceTest test`

Expected: PASS；同一幂等键重放时只产生一条审批记录。

- [ ] **Step 5: 执行编译检查，不提交代码。**

Run: `mvn -DskipTests compile`

Expected: 编译通过；不执行暂存、提交或推送。

## Task 4: 实现长期记忆与候选记忆审核

**Files:**
- Create: `src/main/java/com/laisi/bridge/memory/MemoryScope.java`
- Create: `src/main/java/com/laisi/bridge/memory/AgentMemory.java`
- Create: `src/main/java/com/laisi/bridge/memory/MemoryCandidate.java`
- Create: `src/main/java/com/laisi/bridge/memory/MemoryService.java`
- Create: `src/main/resources/db/migration/V4__memory_schema.sql`
- Test: `src/test/java/com/laisi/bridge/memory/MemoryServiceTest.java`

**Interfaces:**
- Produces: `MemoryService#findForAgent(String, Long, String)` 和 `MemoryService#approveCandidate(Long, String)`。
- Consumes: Agent 标识、项目标识和任务标识。

- [ ] **Step 1: 写出跨 Agent 隔离的失败测试。**

```java
@Test
void advertisingAgent不得读取legacyAgent专属记忆() {
    memoryService.saveApproved(agentOnlyMemory("legacy-agent", "支付回调必须校验金额"));

    List<AgentMemory> memories = memoryService.findForAgent("advertising-agent", null, "operation-server");

    assertThat(memories).isEmpty();
}
```

- [ ] **Step 2: 运行测试确认失败。**

Run: `mvn -Dtest=MemoryServiceTest test`

Expected: FAIL，因为记忆范围过滤尚未实现。

- [ ] **Step 3: 实现范围、来源、置信状态和敏感字段校验。**

```java
public enum MemoryScope {
    AGENT,
    DOMAIN,
    PROJECT,
    TASK
}
```

在 `V4__memory_schema.sql` 中创建 `agent_memory` 和 `memory_candidate` 表。`MemoryService#findForAgent` 必须只返回该 Agent 可见的 `AGENT` 记忆、授权领域记忆、匹配项目的 `PROJECT` 记忆和当前任务记忆。`approveCandidate` 将审核通过的候选记忆写入 `agent_memory`，并拒绝包含密钥、令牌、支付原文和身份证样式字段的内容。

- [ ] **Step 4: 运行记忆测试。**

Run: `mvn -Dtest=MemoryServiceTest test`

Expected: PASS；跨 Agent 数据不可见，候选记忆审批后才可检索。

- [ ] **Step 5: 运行模块测试，不提交代码。**

Run: `mvn -Dtest=MemoryServiceTest test`

Expected: PASS；不执行暂存、提交或推送。

## Task 5: 实现受控 worktree 与命令执行器

**Files:**
- Create: `src/main/java/com/laisi/bridge/workspace/SafeCommandRunner.java`
- Create: `src/main/java/com/laisi/bridge/workspace/WorkspaceService.java`
- Create: `src/main/java/com/laisi/bridge/workspace/WorkspaceSession.java`
- Create: `src/main/resources/db/migration/V5__workspace_session_schema.sql`
- Test: `src/test/java/com/laisi/bridge/workspace/SafeCommandRunnerTest.java`

**Interfaces:**
- Consumes: `BridgeProperties#getRepositories()`、任务编号和授权仓库编号。
- Produces: `WorkspaceService#create(Long, String, String)` 和 `SafeCommandRunner#run(Path, List<String>)`。

- [ ] **Step 1: 编写拒绝危险 Git 命令的失败测试。**

```java
@Test
void 应拒绝gitResetHard() {
    assertThatThrownBy(() -> commandRunner.run(repositoryPath, List.of("git", "reset", "--hard")))
        .isInstanceOf(BusinessException.class)
        .hasMessageContaining("不允许执行");
}
```

- [ ] **Step 2: 运行测试确认失败。**

Run: `mvn -Dtest=SafeCommandRunnerTest test`

Expected: FAIL，因为命令白名单尚未实现。

- [ ] **Step 3: 实现仓库根目录校验、白名单和 worktree 会话。**

```java
private static final Set<List<String>> FORBIDDEN_GIT_PREFIXES = Set.of(
    List.of("git", "add"),
    List.of("git", "commit"),
    List.of("git", "push"),
    List.of("git", "reset"),
    List.of("git", "clean")
);
```

在 `V5__workspace_session_schema.sql` 中创建 `workspace_session` 表。`WorkspaceService#create` 只允许配置中的本地仓库路径，创建 `task/{taskId}-{slug}` 分支对应的 worktree，并在 `workspace_session` 保存基准提交、路径和状态。执行器仅允许 `git status`、`git diff`、`git worktree add`、`mvn test`、`pnpm test` 等已声明前缀；所有调用写入任务事件。

- [ ] **Step 4: 运行安全执行器测试。**

Run: `mvn -Dtest=SafeCommandRunnerTest test`

Expected: PASS；危险命令和仓库外路径均被拒绝。

- [ ] **Step 5: 手工验证不影响业务仓库，再检查工作区。**

Run: `git -C /Users/young/idea/ls/healthTracker status --short && git status --short`

Expected: 业务仓库原有改动保持不变；不执行暂存、提交或推送。

## Task 6: 实现 Agent 上下文组装、心跳与结构化结果

**Files:**
- Create: `src/main/java/com/laisi/bridge/orchestration/AgentProfile.java`
- Create: `src/main/java/com/laisi/bridge/orchestration/AgentContext.java`
- Create: `src/main/java/com/laisi/bridge/orchestration/AgentExecutionResult.java`
- Create: `src/main/java/com/laisi/bridge/orchestration/AgentExecutor.java`
- Create: `src/main/java/com/laisi/bridge/orchestration/OrchestrationService.java`
- Test: `src/test/java/com/laisi/bridge/orchestration/OrchestrationServiceTest.java`

**Interfaces:**
- Consumes: `TaskService`、`MemoryService#findForAgent` 和 `WorkspaceService#create`。
- Produces: `OrchestrationService#start(Long)`、`OrchestrationService#recordHeartbeat(Long, int)` 与 `AgentExecutionResult`。

- [ ] **Step 1: 编写 Agent 上下文隔离的失败测试。**

```java
@Test
void 应只向Agent注入本任务和可见记忆() {
    AgentContext context = orchestrationService.buildContext(taskId, "legacy-agent");

    assertThat(context.taskId()).isEqualTo(taskId);
    assertThat(context.memories()).allMatch(memory -> memory.isVisibleTo("legacy-agent"));
    assertThat(context.memories()).noneMatch(memory -> memory.content().contains("Facebook"));
}
```

- [ ] **Step 2: 运行测试确认失败。**

Run: `mvn -Dtest=OrchestrationServiceTest test`

Expected: FAIL，因为上下文组装器尚未实现。

- [ ] **Step 3: 实现调度服务与结构化执行结果。**

```java
public record AgentExecutionResult(
    String summary,
    int progress,
    TaskStatus status,
    List<String> changedFiles,
    List<String> commandsRun,
    String testResult,
    List<String> blockers,
    List<String> reviewFocus,
    List<String> candidateMemories
) {
}
```

`OrchestrationService#start` 只允许已批准分配的任务，获取 Redis 锁，创建或复用 worktree，组装 `AgentContext` 后调用 `AgentExecutor`。心跳保存到 Redis，并同步写入 `task_event`；超时任务转换为 `BLOCKED` 并记录“疑似阻塞”。

- [ ] **Step 4: 运行编排测试。**

Run: `mvn -Dtest=OrchestrationServiceTest test`

Expected: PASS；上下文不泄漏，心跳和阻塞均生成事件。

- [ ] **Step 5: 执行完整单元测试，不提交代码。**

Run: `mvn test`

Expected: PASS；不执行暂存、提交或推送。

## Task 7: 实现飞书回调、卡片渲染和进度更新

**Files:**
- Create: `src/main/java/com/laisi/bridge/feishu/FeishuSignatureVerifier.java`
- Create: `src/main/java/com/laisi/bridge/feishu/FeishuCallbackController.java`
- Create: `src/main/java/com/laisi/bridge/feishu/TaskCardFactory.java`
- Create: `src/main/java/com/laisi/bridge/feishu/FeishuCardService.java`
- Create: `src/main/resources/db/migration/V6__feishu_card_schema.sql`
- Test: `src/test/java/com/laisi/bridge/feishu/FeishuCallbackControllerTest.java`

**Interfaces:**
- Consumes: `ApprovalService#approve`、`TaskService` 和 `OrchestrationService`。
- Produces: `POST /api/feishu/callback`，处理 `approve_design`、`approve_assignment`、`return_task`、`approve_acceptance`、`start_task`、`record_progress`。

- [ ] **Step 1: 写出无效签名被拒绝的失败测试。**

```java
@Test
void 无效飞书签名应返回401() throws Exception {
    mockMvc.perform(post("/api/feishu/callback")
            .header("X-Lark-Request-Timestamp", "1710000000")
            .header("X-Lark-Signature", "invalid")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"action\":\"approve_design\"}"))
        .andExpect(status().isUnauthorized());
}
```

- [ ] **Step 2: 运行测试确认失败。**

Run: `mvn -Dtest=FeishuCallbackControllerTest test`

Expected: FAIL，因为回调控制器与验签器尚未实现。

- [ ] **Step 3: 实现验签、回调分发和四类卡片。**

```java
public interface TaskCardFactory {

    Map<String, Object> createDesignCard(Task task);

    Map<String, Object> createAssignmentCard(Task task, List<Task> children);

    Map<String, Object> createProgressCard(Task task, List<TaskEvent> events);

    Map<String, Object> createDeliveryCard(Task task, AgentExecutionResult result);
}
```

在 `V6__feishu_card_schema.sql` 中创建 `feishu_card_instance` 表。验签器使用飞书应用配置的签名密钥校验时间戳、请求体和签名。回调先以 `requestId` 写入 `feishu_card_instance` 去重，再按动作调用审批或编排服务。卡片只显示任务、进度、变更摘要、测试、风险和脱敏阻塞项。

- [ ] **Step 4: 运行飞书适配器测试。**

Run: `mvn -Dtest=FeishuCallbackControllerTest test`

Expected: PASS；无效签名返回 401，有效的重复回调只处理一次。

- [ ] **Step 5: 启动本地服务并验证健康检查，不提交代码。**

Run: `mvn spring-boot:run`

Expected: 服务启动后可通过 `GET /actuator/health` 获得 `UP`；停止进程后不执行暂存、提交或推送。

## Task 8: 端到端验证、运行文档与交付检查

**Files:**
- Create: `src/test/java/com/laisi/bridge/CollaborationFlowIntegrationTest.java`
- Create: `README.md`
- Modify: `src/main/resources/application.yml`

**Interfaces:**
- Consumes: Tasks 1 至 7 的公开接口。
- Produces: 可重复的本地运行说明、环境变量清单与从需求卡片到待手动提交的验收测试。

- [ ] **Step 1: 写出完整流程的失败集成测试。**

```java
@Test
void 需求批准开发审查测试验收后应进入已交付() {
    Long taskId = flowFixture.createRequirementAndTask();

    flowFixture.approveDesign(taskId);
    flowFixture.approveAssignment(taskId);
    flowFixture.reportDevelopmentResult(taskId);
    flowFixture.completeReviewAndQa(taskId);
    flowFixture.approveAcceptance(taskId);

    assertThat(taskService.get(taskId).getStatus()).isEqualTo(TaskStatus.DELIVERED);
    assertThat(workspaceService.hasCommitOrPushOperation(taskId)).isFalse();
}
```

- [ ] **Step 2: 运行集成测试确认失败。**

Run: `mvn -Dtest=CollaborationFlowIntegrationTest test`

Expected: FAIL，直到审批、编排、审查和验收链路全部接通。

- [ ] **Step 3: 补齐集成所需实现并编写运行文档。**

在 `README.md` 说明 Java 17、MySQL、Redis、Flyway、飞书应用配置项、四仓库路径、启动命令和本地回调测试方式。以 `FEISHU_APP_ID`、`FEISHU_APP_SECRET`、`FEISHU_VERIFICATION_TOKEN`、`FEISHU_SIGNING_SECRET` 等环境变量引用敏感配置；README 和配置文件不得写入真实值。

- [ ] **Step 4: 运行全量验证。**

Run: `mvn test && mvn -DskipTests package`

Expected: 全部测试和构建通过；集成测试证明最终状态为 `DELIVERED` 且没有提交或推送操作。

- [ ] **Step 5: 进行交付前安全检查，不提交代码。**

Run: `grep -RInE '(FEISHU_APP_SECRET|FEISHU_SIGNING_SECRET)=[^$[:space:]]+' src README.md || true`

Expected: 不输出真实密钥；确认没有令牌或业务仓库改动被写入本项目；不执行暂存、提交或推送。

## 覆盖检查

- 飞书卡片、验签和审批：Task 3、Task 7。
- 任务、拆分依赖、状态与进度事件：Task 2、Task 6。
- Agent 独立上下文和长期记忆：Task 4、Task 6。
- MySQL 与 Redis 分工：Task 1、Task 2、Task 4、Task 6。
- 四仓库配置与 worktree 隔离：Task 1、Task 5。
- Reviewer、QA 与最终人工验收：Task 2、Task 3、Task 8。
- 安全、审计、禁止自动提交推送：Task 3、Task 5、Task 7、Task 8。
