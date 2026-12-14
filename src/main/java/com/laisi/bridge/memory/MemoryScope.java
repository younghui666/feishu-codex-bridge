package com.laisi.bridge.memory;

/**
 * 长期记忆的可见范围；每种范围均由 {@link MemoryService} 按请求上下文严格过滤。
 */
public enum MemoryScope {

    /** 仅记忆所属 Agent 可读取。 */
    AGENT,

    /** 仅具备领域授权的 Agent 可读取。 */
    DOMAIN,

    /** 仅当前项目可读取。 */
    PROJECT,

    /** 仅当前任务可读取。 */
    TASK
}
