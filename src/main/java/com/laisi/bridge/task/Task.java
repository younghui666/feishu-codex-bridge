package com.laisi.bridge.task;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * 表示由协作服务跟踪的任务，仅保存任务事实，不包含状态机决策。
 */
@TableName("task")
public class Task {

    /** 任务主键。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 父任务主键；顶级任务为空。 */
    private Long parentTaskId;

    /** 关联的项目仓库表主键。 */
    private Long projectRepositoryId;

    /** 任务负责人 Agent 编码。 */
    private String assigneeAgentCode;

    /** 任务标题。 */
    private String title;

    /** 当前协作状态。 */
    private TaskStatus status;

    /** 使用者验收任务时应满足的标准。 */
    private String acceptanceCriteria;

    /** 任务关联的工作分支名称。 */
    private String branchName;

    /** 创建时间。 */
    @TableField("created_at")
    private LocalDateTime createdAt;

    /** 最后更新时间。 */
    @TableField("updated_at")
    private LocalDateTime updatedAt;

    /**
     * 返回任务主键。
     *
     * @return 任务主键
     */
    public Long getId() {
        return id;
    }

    /**
     * 设置任务主键。
     *
     * @param id 任务主键
     */
    public void setId(Long id) {
        this.id = id;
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
     * 返回关联项目仓库表主键。
     *
     * @return 项目仓库表主键
     */
    public Long getProjectRepositoryId() {
        return projectRepositoryId;
    }

    /**
     * 设置关联项目仓库表主键。
     *
     * @param projectRepositoryId 项目仓库表主键
     */
    public void setProjectRepositoryId(Long projectRepositoryId) {
        this.projectRepositoryId = projectRepositoryId;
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
     * 返回当前协作状态。
     *
     * @return 当前协作状态
     */
    public TaskStatus getStatus() {
        return status;
    }

    /**
     * 设置当前协作状态。
     *
     * @param status 当前协作状态
     */
    public void setStatus(TaskStatus status) {
        this.status = status;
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

    /**
     * 返回创建时间。
     *
     * @return 创建时间
     */
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    /**
     * 设置创建时间。
     *
     * @param createdAt 创建时间
     */
    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    /**
     * 返回最后更新时间。
     *
     * @return 最后更新时间
     */
    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    /**
     * 设置最后更新时间。
     *
     * @param updatedAt 最后更新时间
     */
    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
