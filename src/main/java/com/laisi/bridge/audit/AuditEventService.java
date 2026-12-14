package com.laisi.bridge.audit;

import com.laisi.bridge.common.BusinessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * 负责持久化关键业务操作的审计事件，不参与审批和状态流转决策。
 */
@Service
public class AuditEventService {

    /** 用于写入和统计审计事件的数据库访问对象。 */
    private final JdbcTemplate jdbcTemplate;

    /**
     * 创建审计事件服务。
     *
     * @param jdbcTemplate 数据库访问对象
     */
    public AuditEventService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * 记录一次与任务关联的不可变审计事件。
     *
     * @param taskId 所属任务主键
     * @param operatorOpenId 操作者飞书用户 Open ID
     * @param action 操作动作
     */
    public void append(Long taskId, String operatorOpenId, String action) {
        if (taskId == null) {
            throw new BusinessException("任务编号不能为空");
        }
        if (operatorOpenId == null || operatorOpenId.isBlank()) {
            throw new BusinessException("操作者不能为空");
        }
        if (action == null || action.isBlank()) {
            throw new BusinessException("审计动作不能为空");
        }

        jdbcTemplate.update(
            "INSERT INTO audit_event (task_id, operator_open_id, action) VALUES (?, ?, ?)",
            taskId,
            operatorOpenId,
            action
        );
    }

    /**
     * 统计指定任务已经记录的审计事件数量。
     *
     * @param taskId 任务主键
     * @return 审计事件数量
     */
    public int countByTaskId(Long taskId) {
        Integer count = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM audit_event WHERE task_id = ?",
            Integer.class,
            taskId
        );
        return count == null ? 0 : count;
    }
}
