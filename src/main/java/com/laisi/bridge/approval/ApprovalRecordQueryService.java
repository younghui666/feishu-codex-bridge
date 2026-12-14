package com.laisi.bridge.approval;

import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSet;

/**
 * 在独立事务中读取审批记录，专门用于唯一键竞争后获取其他事务已提交的结果。
 */
@Service
public class ApprovalRecordQueryService {

    /** 用于读取审批记录的数据库访问对象。 */
    private final JdbcTemplate jdbcTemplate;

    /**
     * 创建审批记录独立读取服务。
     *
     * @param jdbcTemplate 数据库访问对象
     */
    public ApprovalRecordQueryService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * 在独立的读已提交事务中查询幂等键对应的审批记录，避免复用调用方的可重复读快照。
     *
     * @param idempotencyKey 审批回调幂等键
     * @return 已提交的审批记录；不存在时返回 {@code null}
     */
    @Transactional(
        propagation = Propagation.REQUIRES_NEW,
        isolation = Isolation.READ_COMMITTED,
        readOnly = true
    )
    public ApprovalRecord findByIdempotencyKey(String idempotencyKey) {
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
}
