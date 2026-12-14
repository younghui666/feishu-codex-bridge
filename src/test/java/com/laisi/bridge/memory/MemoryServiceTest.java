package com.laisi.bridge.memory;

import com.laisi.bridge.common.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 验证长期记忆的可见性隔离、候选审核和敏感内容拦截规则。
 */
@SpringBootTest
@TestExecutionListeners(
    listeners = DependencyInjectionTestExecutionListener.class,
    mergeMode = TestExecutionListeners.MergeMode.REPLACE_DEFAULTS
)
class MemoryServiceTest {

    /** 长期记忆应用服务。 */
    @Autowired
    private MemoryService memoryService;

    /** 用于准备领域授权资料的数据库访问对象。 */
    @Autowired
    private JdbcTemplate jdbcTemplate;

    /**
     * 清除记忆测试写入的数据，避免同一上下文中的测试相互影响。
     */
    @BeforeEach
    void cleanMemoryData() {
        jdbcTemplate.update("DELETE FROM memory_candidate");
        jdbcTemplate.update("DELETE FROM agent_memory");
        jdbcTemplate.update("DELETE FROM agent_profile WHERE agent_code = ?", "operation-agent");
    }

    /**
     * 防止任意 Agent 读取另一 Agent 的专属记忆。
     */
    @Test
    void advertisingAgent不得读取legacyAgent专属记忆() {
        memoryService.saveApproved(agentOnlyMemory("legacy-agent", "支付回调必须校验金额"));

        List<AgentMemory> memories = memoryService.findForAgent(
            "advertising-agent",
            null,
            "operation-server"
        );

        assertThat(memories).isEmpty();
    }

    /**
     * 验证领域记忆仅对被授权访问该领域的 Agent 可见。
     */
    @Test
    void 仅返回Agent获授权领域的领域记忆() {
        createAgentProfile("operation-agent", "operation-server");
        memoryService.saveApproved(domainMemory("operation-server", "接口异常统一返回业务错误码"));

        List<AgentMemory> memories = memoryService.findForAgent(
            "operation-agent",
            null,
            "operation-server"
        );

        assertThat(memories).extracting(AgentMemory::getContent)
            .containsExactly("接口异常统一返回业务错误码");
        assertThat(memoryService.findForAgent("legacy-agent", null, "operation-server"))
            .isEmpty();
    }

    /**
     * 验证项目和任务记忆只能在完全匹配的请求范围内读取。
     */
    @Test
    void 项目和任务记忆必须匹配当前请求范围() {
        memoryService.saveApproved(projectMemory("operation-server", "部署需先执行数据库迁移"));
        memoryService.saveApproved(taskMemory(42001L, "该任务需兼容旧版字段"));

        List<AgentMemory> matchedMemories = memoryService.findForAgent(
            "any-agent",
            42001L,
            "operation-server"
        );

        assertThat(matchedMemories).extracting(AgentMemory::getContent)
            .containsExactlyInAnyOrder("部署需先执行数据库迁移", "该任务需兼容旧版字段");
        assertThat(memoryService.findForAgent("any-agent", 42002L, "operation-admin"))
            .isEmpty();
    }

    /**
     * 验证候选记忆只有审核通过后才会成为可检索的正式记忆。
     */
    @Test
    void 候选记忆审批后才可检索() {
        Long candidateId = memoryService.saveCandidate(
            candidate("operation-agent", "灰度发布后需观察错误率")
        );

        assertThat(memoryService.findForAgent("operation-agent", null, "operation-server"))
            .isEmpty();

        memoryService.approveCandidate(candidateId, "open-id-reviewer");

        assertThat(memoryService.findForAgent("operation-agent", null, "operation-server"))
            .extracting(AgentMemory::getContent)
            .containsExactly("灰度发布后需观察错误率");
    }

    /**
     * 验证审核服务拒绝把敏感内容沉淀为长期记忆。
     */
    @Test
    void 候选记忆包含敏感内容时审核被拒绝() {
        Long candidateId = memoryService.saveCandidate(
            candidate("operation-agent", "访问令牌 token=abc123")
        );

        assertThatThrownBy(() -> memoryService.approveCandidate(candidateId, "open-id-reviewer"))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("敏感");
        assertThat(memoryService.findForAgent("operation-agent", null, "operation-server"))
            .isEmpty();
    }

    /**
     * 构造仅可由指定 Agent 读取的记忆。
     *
     * @param agentCode Agent 标识
     * @param content 记忆内容
     * @return Agent 范围记忆
     */
    private AgentMemory agentOnlyMemory(String agentCode, String content) {
        AgentMemory memory = baseMemory(content);
        memory.setScope(MemoryScope.AGENT);
        memory.setAgentCode(agentCode);
        return memory;
    }

    /**
     * 构造受项目授权控制的领域记忆。
     *
     * @param domainCode 领域标识
     * @param content 记忆内容
     * @return 领域范围记忆
     */
    private AgentMemory domainMemory(String domainCode, String content) {
        AgentMemory memory = baseMemory(content);
        memory.setScope(MemoryScope.DOMAIN);
        memory.setDomainCode(domainCode);
        return memory;
    }

    /**
     * 构造项目范围记忆。
     *
     * @param projectId 项目标识
     * @param content 记忆内容
     * @return 项目范围记忆
     */
    private AgentMemory projectMemory(String projectId, String content) {
        AgentMemory memory = baseMemory(content);
        memory.setScope(MemoryScope.PROJECT);
        memory.setProjectId(projectId);
        return memory;
    }

    /**
     * 构造任务范围记忆。
     *
     * @param taskId 任务主键
     * @param content 记忆内容
     * @return 任务范围记忆
     */
    private AgentMemory taskMemory(Long taskId, String content) {
        AgentMemory memory = baseMemory(content);
        memory.setScope(MemoryScope.TASK);
        memory.setTaskId(taskId);
        return memory;
    }

    /**
     * 构造已审批正式记忆的公共字段。
     *
     * @param content 记忆内容
     * @return 正式记忆
     */
    private AgentMemory baseMemory(String content) {
        AgentMemory memory = new AgentMemory();
        memory.setContent(content);
        memory.setSource("TASK_RETROSPECTIVE");
        memory.setConfidence("HIGH");
        return memory;
    }

    /**
     * 构造待审核的 Agent 专属候选记忆。
     *
     * @param agentCode 提交 Agent 标识
     * @param content 候选内容
     * @return 候选记忆
     */
    private MemoryCandidate candidate(String agentCode, String content) {
        MemoryCandidate candidate = new MemoryCandidate();
        candidate.setScope(MemoryScope.AGENT);
        candidate.setAgentCode(agentCode);
        candidate.setContent(content);
        candidate.setSource("TASK_RETROSPECTIVE");
        candidate.setConfidence("MEDIUM");
        return candidate;
    }

    /**
     * 创建 Agent 对指定项目领域的访问授权。
     *
     * @param agentCode Agent 标识
     * @param allowedRepositoryId 可访问项目标识
     */
    private void createAgentProfile(String agentCode, String allowedRepositoryId) {
        jdbcTemplate.update(
            "INSERT INTO agent_profile (agent_code, display_name, responsibility, allowed_repository_ids) "
                + "VALUES (?, ?, ?, ?)",
            agentCode,
            agentCode,
            "记忆范围测试",
            allowedRepositoryId
        );
    }
}
