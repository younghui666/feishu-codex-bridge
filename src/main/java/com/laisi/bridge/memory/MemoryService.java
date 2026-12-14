package com.laisi.bridge.memory;

import com.laisi.bridge.common.BusinessException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * 管理候选记忆审核与正式记忆检索，确保任何检索均受到 Agent、领域、项目和任务范围约束。
 */
@Service
public class MemoryService {

    /** 正式记忆的唯一可检索状态。 */
    private static final String APPROVED = "APPROVED";

    /** 待审核候选记忆状态。 */
    private static final String PENDING = "PENDING";

    /** 持久化记忆数据的数据库访问对象。 */
    private final JdbcTemplate jdbcTemplate;

    /**
     * 创建长期记忆服务。
     *
     * @param jdbcTemplate 记忆数据访问对象
     */
    public MemoryService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * 保存已经完成审核的正式记忆；该入口同样拒绝敏感内容，避免内部调用绕过安全约束。
     *
     * @param memory 已审核的正式记忆
     * @return 新增记忆主键
     */
    public Long saveApproved(AgentMemory memory) {
        validateMemory(memory);
        rejectSensitiveContent(memory.getContent());
        jdbcTemplate.update(
            "INSERT INTO agent_memory (scope, agent_code, domain_code, project_id, task_id, content, "
                + "source, confidence, status, approved_by) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
            memory.getScope().name(),
            memory.getAgentCode(),
            memory.getDomainCode(),
            memory.getProjectId(),
            memory.getTaskId(),
            memory.getContent(),
            memory.getSource(),
            memory.getConfidence(),
            APPROVED,
            "SYSTEM"
        );
        return jdbcTemplate.queryForObject("SELECT MAX(id) FROM agent_memory", Long.class);
    }

    /**
     * 保存待审核候选记忆；候选不会参与任何正式记忆检索。
     *
     * @param candidate 待审核候选记忆
     * @return 候选记忆主键
     */
    public Long saveCandidate(MemoryCandidate candidate) {
        validateMemory(candidate);
        jdbcTemplate.update(
            "INSERT INTO memory_candidate (scope, agent_code, domain_code, project_id, task_id, content, "
                + "source, confidence, status) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
            candidate.getScope().name(),
            candidate.getAgentCode(),
            candidate.getDomainCode(),
            candidate.getProjectId(),
            candidate.getTaskId(),
            candidate.getContent(),
            candidate.getSource(),
            candidate.getConfidence(),
            PENDING
        );
        return jdbcTemplate.queryForObject("SELECT MAX(id) FROM memory_candidate", Long.class);
    }

    /**
     * 返回调用 Agent 在当前项目和任务上下文中可读取的正式记忆。
     *
     * @param agentCode 请求检索的 Agent 标识
     * @param taskId 当前任务主键，可为空
     * @param projectId 当前项目标识，可为空
     * @return 可见且已审核通过的正式记忆
     */
    public List<AgentMemory> findForAgent(String agentCode, Long taskId, String projectId) {
        validateAgentCode(agentCode);
        return jdbcTemplate.query(
            "SELECT id, scope, agent_code, domain_code, project_id, task_id, content, source, confidence, status "
                + "FROM agent_memory WHERE status = ? ORDER BY id",
            (resultSet, rowNumber) -> mapMemory(resultSet),
            APPROVED
        ).stream().filter(memory -> isVisible(memory, agentCode, taskId, projectId)).toList();
    }

    /**
     * 审核候选记忆，并在校验通过时转写为可检索的正式记忆。
     *
     * @param candidateId 候选记忆主键
     * @param reviewer 审核操作者标识
     * @return 新增的正式记忆
     */
    @Transactional
    public AgentMemory approveCandidate(Long candidateId, String reviewer) {
        if (candidateId == null) {
            throw new BusinessException("候选记忆编号不能为空");
        }
        if (reviewer == null || reviewer.isBlank()) {
            throw new BusinessException("审核人不能为空");
        }
        MemoryCandidate candidate = findPendingCandidate(candidateId);
        rejectSensitiveContent(candidate.getContent());
        jdbcTemplate.update(
            "UPDATE memory_candidate SET status = ?, reviewed_by = ?, reviewed_at = CURRENT_TIMESTAMP "
                + "WHERE id = ? AND status = ?",
            APPROVED,
            reviewer,
            candidateId,
            PENDING
        );
        jdbcTemplate.update(
            "INSERT INTO agent_memory (scope, agent_code, domain_code, project_id, task_id, content, "
                + "source, confidence, status, approved_by) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
            candidate.getScope().name(),
            candidate.getAgentCode(),
            candidate.getDomainCode(),
            candidate.getProjectId(),
            candidate.getTaskId(),
            candidate.getContent(),
            candidate.getSource(),
            candidate.getConfidence(),
            APPROVED,
            reviewer
        );
        candidate.setStatus(APPROVED);
        return candidate;
    }

    /**
     * 判断正式记忆是否落在请求的可见范围内。
     *
     * @param memory 正式记忆
     * @param agentCode 请求 Agent 标识
     * @param taskId 当前任务主键
     * @param projectId 当前项目标识
     * @return 可见时为 {@code true}
     */
    private boolean isVisible(AgentMemory memory, String agentCode, Long taskId, String projectId) {
        return switch (memory.getScope()) {
            case AGENT -> agentCode.equals(memory.getAgentCode());
            case DOMAIN -> isDomainAuthorized(agentCode, memory.getDomainCode());
            case PROJECT -> projectId != null && projectId.equals(memory.getProjectId());
            case TASK -> taskId != null && taskId.equals(memory.getTaskId());
        };
    }

    /**
     * 根据 Agent 档案中配置的允许仓库清单判断领域访问授权。
     *
     * @param agentCode Agent 标识
     * @param domainCode 领域标识
     * @return 已授权时为 {@code true}
     */
    private boolean isDomainAuthorized(String agentCode, String domainCode) {
        if (domainCode == null || domainCode.isBlank()) {
            return false;
        }
        try {
            String allowedRepositoryIds = jdbcTemplate.queryForObject(
                "SELECT allowed_repository_ids FROM agent_profile WHERE agent_code = ? AND enabled = TRUE",
                String.class,
                agentCode
            );
            return allowedRepositoryIds != null
                && Arrays.stream(allowedRepositoryIds.split(","))
                    .map(String::trim)
                    .anyMatch(domainCode::equals);
        } catch (EmptyResultDataAccessException exception) {
            return false;
        }
    }

    /**
     * 查询仍处于待审核状态的候选记忆。
     *
     * @param candidateId 候选记忆主键
     * @return 待审核候选记忆
     */
    private MemoryCandidate findPendingCandidate(Long candidateId) {
        try {
            return jdbcTemplate.queryForObject(
                "SELECT id, scope, agent_code, domain_code, project_id, task_id, content, source, confidence, status "
                    + "FROM memory_candidate WHERE id = ? AND status = ?",
                (resultSet, rowNumber) -> mapCandidate(resultSet),
                candidateId,
                PENDING
            );
        } catch (EmptyResultDataAccessException exception) {
            throw new BusinessException("候选记忆不存在或已审核");
        }
    }

    /**
     * 校验记忆的范围字段、来源和置信等级均完整且与范围一致。
     *
     * @param memory 待保存或待审核的记忆
     */
    private void validateMemory(AgentMemory memory) {
        if (memory == null || memory.getScope() == null) {
            throw new BusinessException("记忆范围不能为空");
        }
        if (memory.getContent() == null || memory.getContent().isBlank()) {
            throw new BusinessException("记忆内容不能为空");
        }
        if (memory.getSource() == null || memory.getSource().isBlank()) {
            throw new BusinessException("记忆来源不能为空");
        }
        if (memory.getConfidence() == null || memory.getConfidence().isBlank()) {
            throw new BusinessException("记忆置信等级不能为空");
        }
        switch (memory.getScope()) {
            case AGENT -> requireText(memory.getAgentCode(), "Agent 标识");
            case DOMAIN -> requireText(memory.getDomainCode(), "领域标识");
            case PROJECT -> requireText(memory.getProjectId(), "项目标识");
            case TASK -> {
                if (memory.getTaskId() == null) {
                    throw new BusinessException("任务编号不能为空");
                }
            }
        }
    }

    /**
     * 拒绝包含凭据、支付原文或身份证号码样式数据的记忆内容。
     *
     * @param content 待审核文本
     */
    private void rejectSensitiveContent(String content) {
        String normalized = content.toLowerCase(Locale.ROOT);
        boolean containsCredential = normalized.matches("(?s).*\\b(api[_-]?key|secret|token|password|密钥|令牌)\\b.*");
        boolean containsPayment = normalized.contains("支付原文") || normalized.contains("payment payload");
        boolean containsIdCard = content.matches("(?s).*\\b\\d{17}[0-9xX]\\b.*");
        if (containsCredential || containsPayment || containsIdCard) {
            throw new BusinessException("记忆内容包含敏感信息");
        }
    }

    /**
     * 校验必要的文本字段。
     *
     * @param value 字段值
     * @param fieldName 字段名称
     */
    private void requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new BusinessException(fieldName + "不能为空");
        }
    }

    /**
     * 校验请求 Agent 标识。
     *
     * @param agentCode Agent 标识
     */
    private void validateAgentCode(String agentCode) {
        requireText(agentCode, "Agent 标识");
    }

    /**
     * 映射正式记忆查询结果。
     *
     * @param resultSet 查询结果
     * @return 正式记忆
     * @throws SQLException 数据库字段读取失败时抛出
     */
    private AgentMemory mapMemory(ResultSet resultSet) throws SQLException {
        AgentMemory memory = new AgentMemory();
        mapFields(resultSet, memory);
        return memory;
    }

    /**
     * 映射候选记忆查询结果。
     *
     * @param resultSet 查询结果
     * @return 候选记忆
     * @throws SQLException 数据库字段读取失败时抛出
     */
    private MemoryCandidate mapCandidate(ResultSet resultSet) throws SQLException {
        MemoryCandidate candidate = new MemoryCandidate();
        mapFields(resultSet, candidate);
        return candidate;
    }

    /**
     * 将共享数据库字段填入记忆对象。
     *
     * @param resultSet 查询结果
     * @param memory 待填充对象
     * @throws SQLException 数据库字段读取失败时抛出
     */
    private void mapFields(ResultSet resultSet, AgentMemory memory) throws SQLException {
        memory.setId(resultSet.getLong("id"));
        memory.setScope(MemoryScope.valueOf(resultSet.getString("scope")));
        memory.setAgentCode(resultSet.getString("agent_code"));
        memory.setDomainCode(resultSet.getString("domain_code"));
        memory.setProjectId(resultSet.getString("project_id"));
        long taskId = resultSet.getLong("task_id");
        memory.setTaskId(resultSet.wasNull() ? null : taskId);
        memory.setContent(resultSet.getString("content"));
        memory.setSource(resultSet.getString("source"));
        memory.setConfidence(resultSet.getString("confidence"));
        memory.setStatus(resultSet.getString("status"));
    }
}
