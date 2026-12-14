package com.laisi.bridge.approval;

import com.laisi.bridge.audit.AuditEventService;
import com.laisi.bridge.common.BusinessException;
import com.laisi.bridge.config.BridgeProperties;
import com.laisi.bridge.task.TaskService;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSet;

/**
 * 执行审批人授权校验、回调幂等控制和审批驱动的任务状态流转。
 */
@Service
public class ApprovalService {

    /** 任务状态机服务。 */
    private final TaskService taskService;

    /** 审批记录读写对象。 */
    private final JdbcTemplate jdbcTemplate;

    /** 操作审计服务。 */
    private final AuditEventService auditEventService;

    /** 协作服务基础配置。 */
    private final BridgeProperties bridgeProperties;

    /** 用于唯一键冲突后读取最新已提交审批记录的独立事务服务。 */
    private final ApprovalRecordQueryService approvalRecordQueryService;

    /**
     * 创建审批服务。
     *
     * @param taskService 任务状态机服务
     * @param jdbcTemplate 审批记录读写对象
     * @param auditEventService 操作审计服务
     * @param bridgeProperties 协作服务基础配置
     * @param approvalRecordQueryService 审批记录独立读取服务
     */
    public ApprovalService(
        TaskService taskService,
        JdbcTemplate jdbcTemplate,
        AuditEventService auditEventService,
        BridgeProperties bridgeProperties,
        ApprovalRecordQueryService approvalRecordQueryService
    ) {
        this.taskService = taskService;
        this.jdbcTemplate = jdbcTemplate;
        this.auditEventService = auditEventService;
        this.bridgeProperties = bridgeProperties;
        this.approvalRecordQueryService = approvalRecordQueryService;
    }

    /**
     * 接受一次审批请求；相同幂等键的重复回调只返回首次审批记录，不重复流转或审计。
     *
     * @param command 审批请求
     * @return 已保存的审批记录
     */
    @Transactional
    public ApprovalRecord approve(ApprovalCommand command) {
        validateCommand(command);
        validateApprover(command.operatorOpenId());
        ApprovalAction action = parseAction(command.action());

        ApprovalRecord existingRecord = findByIdempotencyKey(command.idempotencyKey());
        if (existingRecord != null) {
            validateReplayCommand(existingRecord, command);
            return existingRecord;
        }

        try {
            insertApprovalRecord(command, action);
        } catch (DuplicateKeyException exception) {
            return recoverDuplicateKeyReplay(command, exception);
        }

        taskService.transition(
            command.taskId(),
            action.getTargetStatus(),
            "审批动作：" + action.name()
        );

        auditEventService.append(command.taskId(), command.operatorOpenId(), action.name());
        return findByIdempotencyKey(command.idempotencyKey());
    }

    /**
     * 统计指定任务已经持久化的审批记录数量。
     *
     * @param taskId 任务主键
     * @return 审批记录数量
     */
    public int countByTaskId(Long taskId) {
        Integer count = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM approval_record WHERE task_id = ?",
            Integer.class,
            taskId
        );
        return count == null ? 0 : count;
    }

    /**
     * 校验审批请求的必要字段。
     *
     * @param command 审批请求
     */
    private void validateCommand(ApprovalCommand command) {
        if (command == null) {
            throw new BusinessException("审批参数不能为空");
        }
        if (command.taskId() == null) {
            throw new BusinessException("任务编号不能为空");
        }
        if (command.operatorOpenId() == null || command.operatorOpenId().isBlank()) {
            throw new BusinessException("审批操作者不能为空");
        }
        if (command.idempotencyKey() == null || command.idempotencyKey().isBlank()) {
            throw new BusinessException("幂等键不能为空");
        }
    }

    /**
     * 校验操作者已配置为审批人。
     *
     * @param operatorOpenId 操作者飞书用户 Open ID
     */
    private void validateApprover(String operatorOpenId) {
        if (!bridgeProperties.getApproverOpenIds().contains(operatorOpenId)) {
            throw new BusinessException("操作者不具备审批权限");
        }
    }

    /**
     * 将外部传入的动作文本解析为受支持的审批动作。
     *
     * @param action 外部审批动作文本
     * @return 受支持的审批动作
     */
    private ApprovalAction parseAction(String action) {
        if (action == null || action.isBlank()) {
            throw new BusinessException("审批动作不能为空");
        }
        try {
            return ApprovalAction.valueOf(action);
        } catch (IllegalArgumentException exception) {
            throw new BusinessException("不支持的审批动作：" + action);
        }
    }

    /**
     * 查询指定幂等键已保存的审批记录。
     *
     * @param idempotencyKey 幂等键
     * @return 已保存的审批记录；不存在时返回 {@code null}
     */
    private ApprovalRecord findByIdempotencyKey(String idempotencyKey) {
        try {
            return jdbcTemplate.queryForObject(
                "SELECT id, task_id, action, operator_open_id, idempotency_key, created_at "
                    + "FROM approval_record WHERE idempotency_key = ?",
                (ResultSet resultSet, int rowNumber) -> mapApprovalRecord(resultSet),
                idempotencyKey
            );
        } catch (EmptyResultDataAccessException exception) {
            return null;
        }
    }

    /**
     * 将审批记录查询结果转换为领域对象。
     *
     * @param resultSet 审批记录查询结果
     * @return 审批记录领域对象
     */
    private ApprovalRecord mapApprovalRecord(ResultSet resultSet) throws java.sql.SQLException {
        ApprovalRecord approvalRecord = new ApprovalRecord();
        approvalRecord.setId(resultSet.getLong("id"));
        approvalRecord.setTaskId(resultSet.getLong("task_id"));
        approvalRecord.setAction(resultSet.getString("action"));
        approvalRecord.setOperatorOpenId(resultSet.getString("operator_open_id"));
        approvalRecord.setIdempotencyKey(resultSet.getString("idempotency_key"));
        approvalRecord.setCreatedAt(resultSet.getTimestamp("created_at").toLocalDateTime());
        return approvalRecord;
    }

    /**
     * 防止调用方复用幂等键提交与首次请求不一致的审批内容。
     *
     * @param existingRecord 首次请求产生的审批记录
     * @param command 当前重复请求
     */
    private void validateReplayCommand(ApprovalRecord existingRecord, ApprovalCommand command) {
        if (!existingRecord.getTaskId().equals(command.taskId())
            || !existingRecord.getAction().equals(command.action())
            || !existingRecord.getOperatorOpenId().equals(command.operatorOpenId())) {
            throw new BusinessException("幂等键已用于其他审批请求");
        }
    }

    /**
     * 先通过唯一索引抢占审批幂等键，避免两个并发请求均通过状态校验后重复推进任务。
     *
     * @param command 审批请求
     * @param action 已解析的审批动作
     */
    private void insertApprovalRecord(ApprovalCommand command, ApprovalAction action) {
        jdbcTemplate.update(
            "INSERT INTO approval_record (task_id, action, operator_open_id, idempotency_key) "
                + "VALUES (?, ?, ?, ?)",
            command.taskId(),
            action.name(),
            command.operatorOpenId(),
            command.idempotencyKey()
        );
    }

    /**
     * 唯一索引冲突后读取获胜事务的审批记录，并仅在内容一致时作为成功重放返回。
     *
     * @param command 审批请求
     * @param exception 唯一索引冲突异常
     * @return 获胜事务已保存的审批记录
     */
    private ApprovalRecord recoverDuplicateKeyReplay(
        ApprovalCommand command,
        DuplicateKeyException exception
    ) {
        ApprovalRecord existingRecord = approvalRecordQueryService.findByIdempotencyKey(
            command.idempotencyKey()
        );
        if (existingRecord == null) {
            throw exception;
        }
        validateReplayCommand(existingRecord, command);
        return existingRecord;
    }
}
