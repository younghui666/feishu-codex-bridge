package com.laisi.bridge.approval;

import com.laisi.bridge.task.TaskStatus;

/**
 * 定义审批卡片可提交的动作，以及批准动作对应的目标任务状态。
 */
public enum ApprovalAction {

    /** 批准设计并进入待分配阶段。 */
    DESIGN_APPROVED(TaskStatus.WAITING_ASSIGNMENT),

    /** 批准任务分配并进入开发阶段。 */
    ASSIGNMENT_APPROVED(TaskStatus.DEVELOPING),

    /** 批准最终验收并进入已交付阶段。 */
    ACCEPTANCE_APPROVED(TaskStatus.DELIVERED),

    /** 将当前审批事项退回，并将任务置为阻塞状态等待补充。 */
    RETURNED(TaskStatus.BLOCKED);

    /** 动作执行成功后任务应流转到的状态。 */
    private final TaskStatus targetStatus;

    /**
     * 创建审批动作定义。
     *
     * @param targetStatus 动作执行成功后任务应流转到的状态
     */
    ApprovalAction(TaskStatus targetStatus) {
        this.targetStatus = targetStatus;
    }

    /**
     * 返回动作执行成功后任务应流转到的状态。
     *
     * @return 目标任务状态
     */
    public TaskStatus getTargetStatus() {
        return targetStatus;
    }
}
