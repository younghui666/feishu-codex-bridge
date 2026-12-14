package com.laisi.bridge.approval;

/**
 * 表示一次来自飞书卡片的审批请求，仅携带完成审批校验所需的事实数据。
 *
 * @param taskId 待审批任务的主键
 * @param action 审批动作名称
 * @param operatorOpenId 执行操作的飞书用户 Open ID
 * @param idempotencyKey 用于识别重复回调的唯一键
 */
public record ApprovalCommand(
    Long taskId,
    String action,
    String operatorOpenId,
    String idempotencyKey
) {
}
