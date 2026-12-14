package com.laisi.bridge.approval;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * 表示一次已接受的审批操作，用于审批追溯和飞书回调幂等控制。
 */
@TableName("approval_record")
public class ApprovalRecord {

    /** 审批记录主键。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 被审批任务的主键。 */
    private Long taskId;

    /** 已接受的审批动作。 */
    private String action;

    /** 审批操作者的飞书用户 Open ID。 */
    private String operatorOpenId;

    /** 飞书回调的幂等键。 */
    private String idempotencyKey;

    /** 审批记录创建时间。 */
    @TableField("created_at")
    private LocalDateTime createdAt;

    /**
     * 返回审批记录主键。
     *
     * @return 审批记录主键
     */
    public Long getId() {
        return id;
    }

    /**
     * 设置审批记录主键。
     *
     * @param id 审批记录主键
     */
    public void setId(Long id) {
        this.id = id;
    }

    /**
     * 返回被审批任务的主键。
     *
     * @return 任务主键
     */
    public Long getTaskId() {
        return taskId;
    }

    /**
     * 设置被审批任务的主键。
     *
     * @param taskId 任务主键
     */
    public void setTaskId(Long taskId) {
        this.taskId = taskId;
    }

    /**
     * 返回已接受的审批动作。
     *
     * @return 审批动作
     */
    public String getAction() {
        return action;
    }

    /**
     * 设置已接受的审批动作。
     *
     * @param action 审批动作
     */
    public void setAction(String action) {
        this.action = action;
    }

    /**
     * 返回审批操作者的飞书用户 Open ID。
     *
     * @return 操作者 Open ID
     */
    public String getOperatorOpenId() {
        return operatorOpenId;
    }

    /**
     * 设置审批操作者的飞书用户 Open ID。
     *
     * @param operatorOpenId 操作者 Open ID
     */
    public void setOperatorOpenId(String operatorOpenId) {
        this.operatorOpenId = operatorOpenId;
    }

    /**
     * 返回飞书回调的幂等键。
     *
     * @return 幂等键
     */
    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    /**
     * 设置飞书回调的幂等键。
     *
     * @param idempotencyKey 幂等键
     */
    public void setIdempotencyKey(String idempotencyKey) {
        this.idempotencyKey = idempotencyKey;
    }

    /**
     * 返回审批记录创建时间。
     *
     * @return 创建时间
     */
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    /**
     * 设置审批记录创建时间。
     *
     * @param createdAt 创建时间
     */
    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
