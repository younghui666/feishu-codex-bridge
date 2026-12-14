package com.laisi.bridge.task;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 提供任务聚合的基础持久化操作，不承载跨表业务查询。
 */
@Mapper
public interface TaskMapper extends BaseMapper<Task> {
}
