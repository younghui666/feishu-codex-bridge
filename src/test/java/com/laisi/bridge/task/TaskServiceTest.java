package com.laisi.bridge.task;

import com.laisi.bridge.common.BusinessException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 验证任务状态机与任务事件流的领域集成测试。
 */
@SpringBootTest
@TestExecutionListeners(
    listeners = DependencyInjectionTestExecutionListener.class,
    mergeMode = TestExecutionListeners.MergeMode.REPLACE_DEFAULTS
)
class TaskServiceTest {

    /** 任务领域应用服务。 */
    @Autowired
    private TaskService taskService;

    /** 任务事件应用服务。 */
    @Autowired
    private TaskEventService taskEventService;

    /**
     * 防止状态机被错误放宽，允许任务在设计审批前直接开始开发。
     */
    @Test
    void 未经设计审批不得从待分析直接进入开发中() {
        Long taskId = taskService.create(
            new CreateTaskCommand("导出报表", "operation-server", "operation-backend")
        );

        assertThatThrownBy(() -> taskService.transition(taskId, TaskStatus.DEVELOPING, "开始开发"))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("不允许");
    }

    /**
     * 防止创建或成功状态变更遗漏事件记录，导致协作过程无法追溯。
     */
    @Test
    void 创建任务和合法状态流转会递增事件数量() {
        Long taskId = taskService.create(
            new CreateTaskCommand("导出报表", "operation-server", "operation-backend")
        );

        assertThat(taskEventService.countByTaskId(taskId)).isEqualTo(1);

        taskService.transition(taskId, TaskStatus.WAITING_DESIGN_APPROVAL, "提交设计审批");

        assertThat(taskEventService.countByTaskId(taskId)).isEqualTo(2);
        assertThat(taskService.findById(taskId).getStatus())
            .isEqualTo(TaskStatus.WAITING_DESIGN_APPROVAL);
    }
}
