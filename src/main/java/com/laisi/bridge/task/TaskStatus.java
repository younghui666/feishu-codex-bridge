package com.laisi.bridge.task;

/**
 * 描述任务在协作流程中的固定生命周期状态，不承载状态转换规则。
 */
public enum TaskStatus {

    /** 正在分析需求。 */
    ANALYZING,

    /** 等待使用者确认设计。 */
    WAITING_DESIGN_APPROVAL,

    /** 等待任务分配审批。 */
    WAITING_ASSIGNMENT,

    /** 正在开发。 */
    DEVELOPING,

    /** 等待代码审查。 */
    WAITING_REVIEW,

    /** 等待质量测试。 */
    WAITING_QA,

    /** 等待使用者最终验收。 */
    WAITING_ACCEPTANCE,

    /** 已完成验收并交付。 */
    DELIVERED,

    /** 因风险或异常而暂停处理。 */
    BLOCKED
}
