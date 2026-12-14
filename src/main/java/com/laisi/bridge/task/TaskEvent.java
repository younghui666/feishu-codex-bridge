package com.laisi.bridge.task;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * 表示任务生命周期中不可变的过程事件，可记录状态变更、心跳、阻塞和测试信息。
 */
@TableName("task_event")
public class TaskEvent {

    /** 事件主键。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属任务主键。 */
    private Long taskId;

    /** 事件分类，例如状态变更或心跳。 */
    private String eventType;

    /** 事件的结构化或文本内容。 */
    private String eventContent;

    /** 事件发生时间。 */
    @TableField("created_at")
    private LocalDateTime createdAt;

    /**
     * 返回事件主键。
     *
     * @return 事件主键
     */
    public Long getId() {
        return id;
    }

    /**
     * 设置事件主键。
     *
     * @param id 事件主键
     */
    public void setId(Long id) {
        this.id = id;
    }

    /**
     * 返回所属任务主键。
     *
     * @return 所属任务主键
     */
    public Long getTaskId() {
        return taskId;
    }

    /**
     * 设置所属任务主键。
     *
     * @param taskId 所属任务主键
     */
    public void setTaskId(Long taskId) {
        this.taskId = taskId;
    }

    /**
     * 返回事件分类。
     *
     * @return 事件分类
     */
    public String getEventType() {
        return eventType;
    }

    /**
     * 设置事件分类。
     *
     * @param eventType 事件分类
     */
    public void setEventType(String eventType) {
        this.eventType = eventType;
    }

    /**
     * 返回事件内容。
     *
     * @return 事件内容
     */
    public String getEventContent() {
        return eventContent;
    }

    /**
     * 设置事件内容。
     *
     * @param eventContent 事件内容
     */
    public void setEventContent(String eventContent) {
        this.eventContent = eventContent;
    }

    /**
     * 返回事件发生时间。
     *
     * @return 事件发生时间
     */
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    /**
     * 设置事件发生时间。
     *
     * @param createdAt 事件发生时间
     */
    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
