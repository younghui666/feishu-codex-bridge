package com.laisi.bridge.approval;

import com.laisi.bridge.audit.AuditEventService;
import com.laisi.bridge.common.BusinessException;
import com.laisi.bridge.config.BridgeProperties;
import com.laisi.bridge.task.CreateTaskCommand;
import com.laisi.bridge.task.TaskService;
import com.laisi.bridge.task.TaskStatus;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证审批闸门对操作者权限和任务状态的约束。
 */
@SpringBootTest(properties = "bridge.approver-open-ids[0]=open-id-approver")
@TestExecutionListeners(
    listeners = DependencyInjectionTestExecutionListener.class,
    mergeMode = TestExecutionListeners.MergeMode.REPLACE_DEFAULTS
)
class ApprovalServiceTest {

    /** 审批领域应用服务。 */
    @Autowired
    private ApprovalService approvalService;

    /** 任务领域应用服务。 */
    @Autowired
    private TaskService taskService;

    /** 审计事件应用服务。 */
    @Autowired
    private AuditEventService auditEventService;

    /** 审批记录独立读取服务。 */
    @Autowired
    private ApprovalRecordQueryService approvalRecordQueryService;

    /** 用于构造不同隔离级别测试事务的事务管理器。 */
    @Autowired
    private PlatformTransactionManager transactionManager;

    /** 用于建立外层一致性读视图和写入获胜审批记录的数据库访问对象。 */
    @Autowired
    private JdbcTemplate jdbcTemplate;

    /**
     * 防止只读观察者绕过审批人授权直接推进设计阶段。
     */
    @Test
    void 非审批人不得批准设计() {
        Long taskId = createTaskWaitingForDesignApproval();
        ApprovalCommand command = new ApprovalCommand(
            taskId,
            "DESIGN_APPROVED",
            "open-id-observer",
            "request-1"
        );

        assertThatThrownBy(() -> approvalService.approve(command))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("审批权限");
    }

    /**
     * 防止观察者通过复用已完成审批的幂等键读取审批成功结果。
     */
    @Test
    void 非审批人重放既有幂等键仍被拒绝() {
        Long taskId = createTaskWaitingForDesignApproval();
        ApprovalCommand approverCommand = new ApprovalCommand(
            taskId,
            "DESIGN_APPROVED",
            "open-id-approver",
            "request-authorized-replay-1"
        );
        approvalService.approve(approverCommand);

        ApprovalCommand observerCommand = new ApprovalCommand(
            taskId,
            "DESIGN_APPROVED",
            "open-id-observer",
            "request-authorized-replay-1"
        );

        assertThatThrownBy(() -> approvalService.approve(observerCommand))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("审批权限");
    }

    /**
     * 模拟另一事务先写入相同幂等键的竞争场景，确保当前请求不重复推进任务状态。
     */
    @Test
    void 并发写入冲突后返回既有审批记录且不重复流转任务() {
        Long taskId = createTaskWaitingForDesignApproval();
        ApprovalCommand command = new ApprovalCommand(
            taskId,
            "DESIGN_APPROVED",
            "open-id-approver",
            "request-conflict-replay-1"
        );
        ApprovalRecord existingRecord = createExistingApprovalRecord(command);
        ApprovalService conflictApprovalService = new ApprovalService(
            taskService,
            new UniqueKeyConflictJdbcTemplate(),
            auditEventService,
            createBridgeProperties(),
            new ApprovalRecordQueryService(new ExistingApprovalRecordJdbcTemplate(existingRecord))
        );

        ApprovalRecord actualRecord = conflictApprovalService.approve(command);

        assertThat(actualRecord.getId()).isEqualTo(existingRecord.getId());
        assertThat(taskService.findById(taskId).getStatus())
            .isEqualTo(TaskStatus.WAITING_DESIGN_APPROVAL);
        assertThat(auditEventService.countByTaskId(taskId)).isZero();
    }

    /**
     * 验证独立读取服务能够越过外层可重复读快照，读取另一事务最新提交的审批记录。
     */
    @Test
    void 独立读取服务能够读取外层可重复读快照之后提交的审批记录() {
        Long taskId = createTaskWaitingForDesignApproval();
        String idempotencyKey = "request-requires-new-read-committed-1";
        TransactionTemplate outerTransaction = new TransactionTemplate(transactionManager);
        outerTransaction.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
        outerTransaction.executeWithoutResult(status -> {
            Integer initialSnapshotCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM approval_record WHERE idempotency_key = ?",
                Integer.class,
                idempotencyKey
            );
            assertThat(initialSnapshotCount).isZero();

            TransactionTemplate writerTransaction = new TransactionTemplate(transactionManager);
            writerTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
            writerTransaction.executeWithoutResult(writerStatus -> jdbcTemplate.update(
                "INSERT INTO approval_record (task_id, action, operator_open_id, idempotency_key) "
                    + "VALUES (?, ?, ?, ?)",
                taskId,
                "DESIGN_APPROVED",
                "open-id-approver",
                idempotencyKey
            ));

            Integer repeatedSnapshotCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM approval_record WHERE idempotency_key = ?",
                Integer.class,
                idempotencyKey
            );
            assertThat(repeatedSnapshotCount).isZero();

            ApprovalRecord approvalRecord = approvalRecordQueryService.findByIdempotencyKey(
                idempotencyKey
            );

            assertThat(approvalRecord).isNotNull();
            assertThat(approvalRecord.getTaskId()).isEqualTo(taskId);
        });
    }

    /**
     * 防止飞书重复投递同一回调时重复推进任务或留下多条审批、审计记录。
     */
    @Test
    void 相同幂等键重放只产生一条审批记录和审计事件() {
        Long taskId = createTaskWaitingForDesignApproval();
        ApprovalCommand command = new ApprovalCommand(
            taskId,
            "DESIGN_APPROVED",
            "open-id-approver",
            "request-idempotent-1"
        );

        approvalService.approve(command);
        approvalService.approve(command);

        assertThat(approvalService.countByTaskId(taskId)).isEqualTo(1);
        assertThat(auditEventService.countByTaskId(taskId)).isEqualTo(1);
        assertThat(taskService.findById(taskId).getStatus())
            .isEqualTo(TaskStatus.WAITING_ASSIGNMENT);
    }

    /**
     * 验证审批人批准任务分配会将任务推进至开发中。
     */
    @Test
    void 审批人可以批准任务分配() {
        Long taskId = createTaskWithStatus(TaskStatus.WAITING_ASSIGNMENT);

        approvalService.approve(
            new ApprovalCommand(
                taskId,
                "ASSIGNMENT_APPROVED",
                "open-id-approver",
                "request-assignment-1"
            )
        );

        assertThat(taskService.findById(taskId).getStatus()).isEqualTo(TaskStatus.DEVELOPING);
    }

    /**
     * 验证审批人批准最终验收会将任务推进至已交付。
     */
    @Test
    void 审批人可以批准最终验收() {
        Long taskId = createTaskWithStatus(TaskStatus.WAITING_ACCEPTANCE);

        approvalService.approve(
            new ApprovalCommand(
                taskId,
                "ACCEPTANCE_APPROVED",
                "open-id-approver",
                "request-acceptance-1"
            )
        );

        assertThat(taskService.findById(taskId).getStatus()).isEqualTo(TaskStatus.DELIVERED);
    }

    /**
     * 验证审批人退回设计时会将任务置为阻塞，等待补充后重新分析。
     */
    @Test
    void 审批人可以退回设计() {
        Long taskId = createTaskWaitingForDesignApproval();

        approvalService.approve(
            new ApprovalCommand(
                taskId,
                "RETURNED",
                "open-id-approver",
                "request-returned-1"
            )
        );

        assertThat(taskService.findById(taskId).getStatus()).isEqualTo(TaskStatus.BLOCKED);
    }

    /**
     * 创建并推进测试任务至待设计审批状态。
     *
     * @return 待设计审批任务的主键
     */
    private Long createTaskWaitingForDesignApproval() {
        Long taskId = taskService.create(
            new CreateTaskCommand("审批测试任务", "operation-server", "operation-backend")
        );
        taskService.transition(
            taskId,
            TaskStatus.WAITING_DESIGN_APPROVAL,
            "提交设计审批"
        );
        return taskId;
    }

    /**
     * 创建任务并按既有状态机逐步推进至指定状态。
     *
     * @param targetStatus 目标任务状态
     * @return 指定状态的任务主键
     */
    private Long createTaskWithStatus(TaskStatus targetStatus) {
        Long taskId = createTaskWaitingForDesignApproval();
        if (targetStatus == TaskStatus.WAITING_DESIGN_APPROVAL) {
            return taskId;
        }

        taskService.transition(taskId, TaskStatus.WAITING_ASSIGNMENT, "测试推进待分配");
        if (targetStatus == TaskStatus.WAITING_ASSIGNMENT) {
            return taskId;
        }

        taskService.transition(taskId, TaskStatus.DEVELOPING, "测试推进开发中");
        if (targetStatus == TaskStatus.DEVELOPING) {
            return taskId;
        }

        taskService.transition(taskId, TaskStatus.WAITING_REVIEW, "测试推进待审查");
        taskService.transition(taskId, TaskStatus.WAITING_QA, "测试推进待测试");
        taskService.transition(taskId, TaskStatus.WAITING_ACCEPTANCE, "测试推进待验收");
        if (targetStatus == TaskStatus.WAITING_ACCEPTANCE) {
            return taskId;
        }

        throw new IllegalArgumentException("测试不支持的目标状态：" + targetStatus);
    }

    /**
     * 构造表示其他事务已成功持久化的审批记录。
     *
     * @param command 已成功处理的审批请求
     * @return 既有审批记录
     */
    private ApprovalRecord createExistingApprovalRecord(ApprovalCommand command) {
        ApprovalRecord approvalRecord = new ApprovalRecord();
        approvalRecord.setId(100L);
        approvalRecord.setTaskId(command.taskId());
        approvalRecord.setAction(command.action());
        approvalRecord.setOperatorOpenId(command.operatorOpenId());
        approvalRecord.setIdempotencyKey(command.idempotencyKey());
        approvalRecord.setCreatedAt(LocalDateTime.now());
        return approvalRecord;
    }

    /**
     * 创建仅允许指定测试审批人的配置。
     *
     * @return 审批服务测试配置
     */
    private BridgeProperties createBridgeProperties() {
        BridgeProperties bridgeProperties = new BridgeProperties();
        bridgeProperties.setApproverOpenIds(java.util.List.of("open-id-approver"));
        return bridgeProperties;
    }

    /**
     * 模拟审批记录插入发生唯一键冲突后，数据库可读取获胜事务已保存记录的 JDBC 访问对象。
     */
    private static class UniqueKeyConflictJdbcTemplate extends JdbcTemplate {

        /**
         * 创建唯一键冲突模拟对象。
         */
        private UniqueKeyConflictJdbcTemplate() {
        }

        /**
         * 模拟获胜事务尚未提交前，原事务快照中查询不到审批记录。
         *
         * @param sql 查询语句
         * @param rowMapper 查询结果映射器
         * @param arguments 查询参数
         * @param <T> 映射结果类型
         * @return 查询结果
         */
        @Override
        public <T> T queryForObject(String sql, RowMapper<T> rowMapper, Object... arguments) {
            throw new EmptyResultDataAccessException(1);
        }

        /**
         * 模拟其他事务先提交相同幂等键造成的唯一索引冲突。
         *
         * @param sql 更新语句
         * @param arguments 更新参数
         * @return 不会返回；始终抛出唯一键冲突
         */
        @Override
        public int update(String sql, Object... arguments) {
            throw new DuplicateKeyException("审批幂等键已被其他事务写入");
        }
    }

    /**
     * 模拟独立读取事务可见获胜事务已提交审批记录的 JDBC 访问对象。
     */
    private static class ExistingApprovalRecordJdbcTemplate extends JdbcTemplate {

        /** 获胜事务已提交的审批记录。 */
        private final ApprovalRecord existingRecord;

        /**
         * 创建返回既有审批记录的 JDBC 模拟对象。
         *
         * @param existingRecord 获胜事务已提交的审批记录
         */
        private ExistingApprovalRecordJdbcTemplate(ApprovalRecord existingRecord) {
            this.existingRecord = existingRecord;
        }

        /**
         * 返回独立读取事务可见的既有审批记录。
         *
         * @param sql 查询语句
         * @param rowMapper 查询结果映射器
         * @param arguments 查询参数
         * @param <T> 映射结果类型
         * @return 获胜事务已提交的审批记录
         */
        @Override
        @SuppressWarnings("unchecked")
        public <T> T queryForObject(String sql, RowMapper<T> rowMapper, Object... arguments) {
            return (T) existingRecord;
        }
    }
}
