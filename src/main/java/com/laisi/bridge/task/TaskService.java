package com.laisi.bridge.task;

import com.laisi.bridge.common.BusinessException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

/**
 * 提供任务创建、查询和状态转换能力，并确保成功的状态变化均有对应事件记录。
 */
@Service
public class TaskService {

    /** 允许从每个任务状态到达的下一状态集合。 */
    private static final Map<TaskStatus, Set<TaskStatus>> ALLOWED_TRANSITIONS = createAllowedTransitions();

    /** 任务持久化入口。 */
    private final TaskMapper taskMapper;

    /** 用于解析项目仓库主键的数据库访问对象。 */
    private final JdbcTemplate jdbcTemplate;

    /** 任务过程事件服务。 */
    private final TaskEventService taskEventService;

    /**
     * 创建任务服务。
     *
     * @param taskMapper 任务持久化入口
     * @param jdbcTemplate 数据库访问对象
     * @param taskEventService 任务过程事件服务
     */
    public TaskService(
        TaskMapper taskMapper,
        JdbcTemplate jdbcTemplate,
        TaskEventService taskEventService
    ) {
        this.taskMapper = taskMapper;
        this.jdbcTemplate = jdbcTemplate;
        this.taskEventService = taskEventService;
    }

    /**
     * 创建处于待分析状态的任务，并写入创建事件。
     *
     * @param command 任务创建输入
     * @return 已创建任务的主键
     */
    @Transactional
    public Long create(CreateTaskCommand command) {
        validateCreateCommand(command);

        Task task = new Task();
        task.setTitle(command.getTitle());
        task.setProjectRepositoryId(resolveProjectRepositoryId(command.getRepositoryId()));
        task.setAssigneeAgentCode(command.getAssigneeAgentCode());
        task.setParentTaskId(command.getParentTaskId());
        task.setAcceptanceCriteria(command.getAcceptanceCriteria());
        task.setBranchName(command.getBranchName());
        task.setStatus(TaskStatus.ANALYZING);

        taskMapper.insert(task);
        taskEventService.append(task.getId(), "TASK_CREATED", "任务已创建，等待分析");
        return task.getId();
    }

    /**
     * 按显式状态转换表变更任务状态，并在成功后记录状态变化事件。
     *
     * @param taskId 任务主键
     * @param targetStatus 目标状态
     * @param reason 本次变更原因
     * @return 状态变更后的任务
     */
    @Transactional
    public Task transition(Long taskId, TaskStatus targetStatus, String reason) {
        Task task = findById(taskId);
        TaskStatus currentStatus = task.getStatus();
        validateTransition(currentStatus, targetStatus);

        task.setStatus(targetStatus);
        task.setUpdatedAt(LocalDateTime.now());
        taskMapper.updateById(task);
        taskEventService.append(
            taskId,
            "STATUS_CHANGED",
            currentStatus + " -> " + targetStatus + "：" + normalizeReason(reason)
        );
        return task;
    }

    /**
     * 查询指定任务。
     *
     * @param taskId 任务主键
     * @return 已存在的任务
     */
    public Task findById(Long taskId) {
        if (taskId == null) {
            throw new BusinessException("任务编号不能为空");
        }

        Task task = taskMapper.selectById(taskId);
        if (task == null) {
            throw new BusinessException("任务不存在：" + taskId);
        }
        return task;
    }

    /**
     * 构建覆盖正常协作流程及阻塞分支的显式状态转换表。
     *
     * @return 每个源状态允许到达的目标状态
     */
    private static Map<TaskStatus, Set<TaskStatus>> createAllowedTransitions() {
        Map<TaskStatus, Set<TaskStatus>> transitions = new EnumMap<>(TaskStatus.class);
        transitions.put(
            TaskStatus.ANALYZING,
            Set.of(TaskStatus.WAITING_DESIGN_APPROVAL, TaskStatus.BLOCKED)
        );
        transitions.put(
            TaskStatus.WAITING_DESIGN_APPROVAL,
            Set.of(TaskStatus.WAITING_ASSIGNMENT, TaskStatus.BLOCKED)
        );
        transitions.put(
            TaskStatus.WAITING_ASSIGNMENT,
            Set.of(TaskStatus.DEVELOPING, TaskStatus.BLOCKED)
        );
        transitions.put(
            TaskStatus.DEVELOPING,
            Set.of(TaskStatus.WAITING_REVIEW, TaskStatus.BLOCKED)
        );
        transitions.put(
            TaskStatus.WAITING_REVIEW,
            Set.of(TaskStatus.WAITING_QA, TaskStatus.DEVELOPING, TaskStatus.BLOCKED)
        );
        transitions.put(
            TaskStatus.WAITING_QA,
            Set.of(TaskStatus.WAITING_ACCEPTANCE, TaskStatus.DEVELOPING, TaskStatus.BLOCKED)
        );
        transitions.put(
            TaskStatus.WAITING_ACCEPTANCE,
            Set.of(TaskStatus.DELIVERED, TaskStatus.DEVELOPING, TaskStatus.BLOCKED)
        );
        transitions.put(TaskStatus.DELIVERED, Set.of());
        transitions.put(TaskStatus.BLOCKED, Set.of(TaskStatus.ANALYZING));
        return Map.copyOf(transitions);
    }

    /**
     * 校验任务创建输入的必要字段。
     *
     * @param command 任务创建输入
     */
    private void validateCreateCommand(CreateTaskCommand command) {
        if (command == null) {
            throw new BusinessException("创建任务参数不能为空");
        }
        if (command.getTitle() == null || command.getTitle().isBlank()) {
            throw new BusinessException("任务标题不能为空");
        }
        if (command.getRepositoryId() == null || command.getRepositoryId().isBlank()) {
            throw new BusinessException("项目仓库标识不能为空");
        }
        if (command.getAssigneeAgentCode() == null || command.getAssigneeAgentCode().isBlank()) {
            throw new BusinessException("任务负责人不能为空");
        }
    }

    /**
     * 解析项目仓库业务标识对应的数据库主键，确保任务只关联已登记的仓库。
     *
     * @param repositoryId 项目仓库业务标识
     * @return 项目仓库表主键
     */
    private Long resolveProjectRepositoryId(String repositoryId) {
        try {
            return jdbcTemplate.queryForObject(
                "SELECT id FROM project_repository WHERE repository_id = ?",
                Long.class,
                repositoryId
            );
        } catch (EmptyResultDataAccessException exception) {
            throw new BusinessException("项目仓库不存在：" + repositoryId);
        }
    }

    /**
     * 依据显式状态转换表校验状态变化，拒绝任何跳跃或终态后的变化。
     *
     * @param currentStatus 当前状态
     * @param targetStatus 目标状态
     */
    private void validateTransition(TaskStatus currentStatus, TaskStatus targetStatus) {
        if (targetStatus == null) {
            throw new BusinessException("目标任务状态不能为空");
        }
        if (!ALLOWED_TRANSITIONS.getOrDefault(currentStatus, Set.of()).contains(targetStatus)) {
            throw new BusinessException(
                "不允许任务从 " + currentStatus + " 流转到 " + targetStatus
            );
        }
    }

    /**
     * 将空白变更原因标准化为可追溯的默认文本。
     *
     * @param reason 调用方提供的变更原因
     * @return 用于事件记录的原因文本
     */
    private String normalizeReason(String reason) {
        if (reason == null || reason.isBlank()) {
            return "未提供原因";
        }
        return reason;
    }
}
