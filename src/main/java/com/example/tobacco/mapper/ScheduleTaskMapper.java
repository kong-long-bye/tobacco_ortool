package com.example.tobacco.mapper;

import com.example.tobacco.entity.ScheduleTask;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 排班任务 Mapper。
 */
@Mapper
public interface ScheduleTaskMapper {

    /**
     * 批量新增排班任务。
     *
     * @param items 排班任务列表
     * @return 影响行数
     */
    int batchInsert(@Param("items") List<ScheduleTask> items);

    /**
     * 查询某个排班方案下的任务列表。
     *
     * @param planId 排班方案ID
     * @return 任务列表
     */
    List<ScheduleTask> selectByPlanId(@Param("planId") Long planId);

    /**
     * 查询某个排班计划涉及的批次ID，用于删除计划时恢复批次状态。
     *
     * @param planId 排班计划ID
     * @return 批次ID列表
     */
    List<Long> selectBatchIdsByPlanId(@Param("planId") Long planId);

    /**
     * 删除某个排班计划下的全部任务。
     *
     * @param planId 排班计划ID
     * @return 影响行数
     */
    int deleteByPlanId(@Param("planId") Long planId);
}
