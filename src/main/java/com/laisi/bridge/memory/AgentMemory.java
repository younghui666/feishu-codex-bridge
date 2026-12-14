package com.laisi.bridge.memory;

/**
 * 已经审核通过的长期记忆；本对象不承载候选或未经审核的内容。
 */
public class AgentMemory {

    /** 长期记忆主键。 */
    private Long id;

    /** 记忆的可见范围。 */
    private MemoryScope scope;

    /** Agent 范围记忆的所属 Agent 标识。 */
    private String agentCode;

    /** 领域范围记忆所归属的授权领域标识。 */
    private String domainCode;

    /** 项目范围记忆所归属的项目标识。 */
    private String projectId;

    /** 任务范围记忆所归属的任务主键。 */
    private Long taskId;

    /** 经审核后可供检索的记忆正文。 */
    private String content;

    /** 记忆产生来源。 */
    private String source;

    /** 审核确认后的置信等级。 */
    private String confidence;

    /** 记忆审核状态，正式表中只能为 APPROVED。 */
    private String status;

    /**
     * 返回长期记忆主键。
     *
     * @return 长期记忆主键
     */
    public Long getId() {
        return id;
    }

    /**
     * 设置长期记忆主键。
     *
     * @param id 长期记忆主键
     */
    public void setId(Long id) {
        this.id = id;
    }

    /**
     * 返回可见范围。
     *
     * @return 可见范围
     */
    public MemoryScope getScope() {
        return scope;
    }

    /**
     * 设置可见范围。
     *
     * @param scope 可见范围
     */
    public void setScope(MemoryScope scope) {
        this.scope = scope;
    }

    /**
     * 返回所属 Agent 标识。
     *
     * @return 所属 Agent 标识
     */
    public String getAgentCode() {
        return agentCode;
    }

    /**
     * 设置所属 Agent 标识。
     *
     * @param agentCode 所属 Agent 标识
     */
    public void setAgentCode(String agentCode) {
        this.agentCode = agentCode;
    }

    /**
     * 返回授权领域标识。
     *
     * @return 授权领域标识
     */
    public String getDomainCode() {
        return domainCode;
    }

    /**
     * 设置授权领域标识。
     *
     * @param domainCode 授权领域标识
     */
    public void setDomainCode(String domainCode) {
        this.domainCode = domainCode;
    }

    /**
     * 返回项目标识。
     *
     * @return 项目标识
     */
    public String getProjectId() {
        return projectId;
    }

    /**
     * 设置项目标识。
     *
     * @param projectId 项目标识
     */
    public void setProjectId(String projectId) {
        this.projectId = projectId;
    }

    /**
     * 返回任务主键。
     *
     * @return 任务主键
     */
    public Long getTaskId() {
        return taskId;
    }

    /**
     * 设置任务主键。
     *
     * @param taskId 任务主键
     */
    public void setTaskId(Long taskId) {
        this.taskId = taskId;
    }

    /**
     * 返回记忆正文。
     *
     * @return 记忆正文
     */
    public String getContent() {
        return content;
    }

    /**
     * 设置记忆正文。
     *
     * @param content 记忆正文
     */
    public void setContent(String content) {
        this.content = content;
    }

    /**
     * 返回记忆来源。
     *
     * @return 记忆来源
     */
    public String getSource() {
        return source;
    }

    /**
     * 设置记忆来源。
     *
     * @param source 记忆来源
     */
    public void setSource(String source) {
        this.source = source;
    }

    /**
     * 返回置信等级。
     *
     * @return 置信等级
     */
    public String getConfidence() {
        return confidence;
    }

    /**
     * 设置置信等级。
     *
     * @param confidence 置信等级
     */
    public void setConfidence(String confidence) {
        this.confidence = confidence;
    }

    /**
     * 返回审核状态。
     *
     * @return 审核状态
     */
    public String getStatus() {
        return status;
    }

    /**
     * 设置审核状态。
     *
     * @param status 审核状态
     */
    public void setStatus(String status) {
        this.status = status;
    }
}
