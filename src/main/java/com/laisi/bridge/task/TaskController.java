package com.laisi.bridge.task;

import com.laisi.bridge.common.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 提供任务创建和查询的 HTTP 接口，不承载状态机规则。
 */
@RestController
@RequestMapping("/api/tasks")
public class TaskController {

    /** 任务领域应用服务。 */
    private final TaskService taskService;

    /**
     * 创建任务控制器。
     *
     * @param taskService 任务领域应用服务
     */
    public TaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    /**
     * 创建一条待分析任务。
     *
     * @param request 创建任务请求
     * @return 新创建任务的主键
     */
    @PostMapping
    public ApiResponse<Long> create(@Valid @RequestBody CreateTaskRequest request) {
        Long taskId = taskService.create(
            new CreateTaskCommand(
                request.getTitle(),
                request.getRepositoryId(),
                request.getAssigneeAgentCode(),
                request.getParentTaskId(),
                request.getAcceptanceCriteria(),
                request.getBranchName()
            )
        );
        return ApiResponse.success(taskId);
    }

    /**
     * 查询任务当前事实。
     *
     * @param taskId 任务主键
     * @return 任务详情
     */
    @GetMapping("/{taskId}")
    public ApiResponse<Task> findById(@PathVariable Long taskId) {
        return ApiResponse.success(taskService.findById(taskId));
    }

    /**
     * 表示创建任务接口接收的 JSON 请求体，仅负责接口参数校验。
     */
    public static class CreateTaskRequest {

        /** 任务标题。 */
        @NotBlank(message = "任务标题不能为空")
        private String title;

        /** 项目仓库业务标识。 */
        @NotBlank(message = "项目仓库标识不能为空")
        private String repositoryId;

        /** 任务负责人 Agent 编码。 */
        @NotBlank(message = "任务负责人不能为空")
        private String assigneeAgentCode;

        /** 父任务主键。 */
        private Long parentTaskId;

        /** 验收标准。 */
        private String acceptanceCriteria;

        /** 工作分支名称。 */
        private String branchName;

        /**
         * 返回任务标题。
         *
         * @return 任务标题
         */
        public String getTitle() {
            return title;
        }

        /**
         * 设置任务标题。
         *
         * @param title 任务标题
         */
        public void setTitle(String title) {
            this.title = title;
        }

        /**
         * 返回项目仓库业务标识。
         *
         * @return 项目仓库业务标识
         */
        public String getRepositoryId() {
            return repositoryId;
        }

        /**
         * 设置项目仓库业务标识。
         *
         * @param repositoryId 项目仓库业务标识
         */
        public void setRepositoryId(String repositoryId) {
            this.repositoryId = repositoryId;
        }

        /**
         * 返回负责人 Agent 编码。
         *
         * @return 负责人 Agent 编码
         */
        public String getAssigneeAgentCode() {
            return assigneeAgentCode;
        }

        /**
         * 设置负责人 Agent 编码。
         *
         * @param assigneeAgentCode 负责人 Agent 编码
         */
        public void setAssigneeAgentCode(String assigneeAgentCode) {
            this.assigneeAgentCode = assigneeAgentCode;
        }

        /**
         * 返回父任务主键。
         *
         * @return 父任务主键
         */
        public Long getParentTaskId() {
            return parentTaskId;
        }

        /**
         * 设置父任务主键。
         *
         * @param parentTaskId 父任务主键
         */
        public void setParentTaskId(Long parentTaskId) {
            this.parentTaskId = parentTaskId;
        }

        /**
         * 返回验收标准。
         *
         * @return 验收标准
         */
        public String getAcceptanceCriteria() {
            return acceptanceCriteria;
        }

        /**
         * 设置验收标准。
         *
         * @param acceptanceCriteria 验收标准
         */
        public void setAcceptanceCriteria(String acceptanceCriteria) {
            this.acceptanceCriteria = acceptanceCriteria;
        }

        /**
         * 返回工作分支名称。
         *
         * @return 工作分支名称
         */
        public String getBranchName() {
            return branchName;
        }

        /**
         * 设置工作分支名称。
         *
         * @param branchName 工作分支名称
         */
        public void setBranchName(String branchName) {
            this.branchName = branchName;
        }
    }
}
