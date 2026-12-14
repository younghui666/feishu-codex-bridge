package com.laisi.bridge.task;

import com.laisi.bridge.common.BusinessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * 负责追加和读取任务过程事件，不负责决定任务状态是否允许变化。
 */
@Service
public class TaskEventService {

    /** 用于写入和汇总任务事件的数据库访问对象。 */
    private final JdbcTemplate jdbcTemplate;

    /**
     * 创建任务事件服务。
     *
     * @param jdbcTemplate 数据库访问对象
     */
    public TaskEventService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * 为指定任务追加不可变的过程事件。
     *
     * @param taskId 所属任务主键
     * @param eventType 事件分类
     * @param eventContent 事件内容
     */
    public void append(Long taskId, String eventType, String eventContent) {
        if (taskId == null) {
            throw new BusinessException("任务编号不能为空");
        }
        if (eventType == null || eventType.isBlank()) {
            throw new BusinessException("事件类型不能为空");
        }

        jdbcTemplate.update(
            "INSERT INTO task_event (task_id, event_type, event_content) VALUES (?, ?, ?)",
            taskId,
            eventType,
            eventContent
        );
    }

    /**
     * 统计一个任务已经记录的过程事件数量。
     *
     * @param taskId 任务主键
     * @return 事件数量
     */
    public int countByTaskId(Long taskId) {
        Integer count = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM task_event WHERE task_id = ?",
            Integer.class,
            taskId
        );
        return count == null ? 0 : count;
    }
}
