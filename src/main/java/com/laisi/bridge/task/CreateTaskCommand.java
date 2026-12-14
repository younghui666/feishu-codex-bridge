package com.laisi.bridge.task;

/**
 * 创建任务时由调用方提供的领域输入，仓库标识使用配置和项目仓库表中的业务标识。
 */
public class CreateTaskCommand {

    /** 任务标题。 */
    private final String title;

    /** 项目仓库业务标识。 */
    private final String repositoryId;

    /** 任务负责人 Agent 编码。 */
    private final String assigneeAgentCode;

    /** 父任务主键；顶级任务为空。 */
    private final Long parentTaskId;

    /** 使用者验收任务时应满足的标准。 */
    private final String acceptanceCriteria;

    /** 任务对应的工作分支名称。 */
    private final String branchName;

    /**
     * 创建仅包含标题、仓库和负责人的任务命令。
     *
     * @param title 任务标题
     * @param repositoryId 项目仓库业务标识
     * @param assigneeAgentCode 任务负责人 Agent 编码
     */
    public CreateTaskCommand(String title, String repositoryId, String assigneeAgentCode) {
        this(title, repositoryId, assigneeAgentCode, null, null, null);
    }

    /**
     * 创建包含父子关系、验收标准和分支信息的任务命令。
     *
     * @param title 任务标题
     * @param repositoryId 项目仓库业务标识
     * @param assigneeAgentCode 任务负责人 Agent 编码
     * @param parentTaskId 父任务主键
     * @param acceptanceCriteria 验收标准
     * @param branchName 工作分支名称
     */
    public CreateTaskCommand(
        String title,
        String repositoryId,
        String assigneeAgentCode,
        Long parentTaskId,
        String acceptanceCriteria,
        String branchName
    ) {
        this.title = title;
        this.repositoryId = repositoryId;
        this.assigneeAgentCode = assigneeAgentCode;
        this.parentTaskId = parentTaskId;
        this.acceptanceCriteria = acceptanceCriteria;
        this.branchName = branchName;
    }

    /**
     * 返回任务标题。
     *
     * @return 任务标题
     */
    public String getTitle() {
        return title;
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
     * 返回任务负责人 Agent 编码。
     *
     * @return 任务负责人 Agent 编码
     */
    public String getAssigneeAgentCode() {
        return assigneeAgentCode;
    }

    /**
     * 返回父任务主键。
     *
     * @return 父任务主键，顶级任务为 {@code null}
     */
    public Long getParentTaskId() {
        return parentTaskId;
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
     * 返回工作分支名称。
     *
     * @return 工作分支名称
     */
    public String getBranchName() {
        return branchName;
    }
}
