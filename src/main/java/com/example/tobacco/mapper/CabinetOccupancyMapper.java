package com.example.tobacco.mapper;

import com.example.tobacco.entity.CabinetOccupancy;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 柜位占用 Mapper。
 */
@Mapper
public interface CabinetOccupancyMapper {

    /**
     * 批量新增柜位占用记录。
     *
     * @param items 柜位占用列表
     * @return 影响行数
     */
    int batchInsert(@Param("items") List<CabinetOccupancy> items);

    /**
     * 查询某个排班方案下的柜位占用记录。
     *
     * @param planId 排班方案ID
     * @return 柜位占用列表
     */
    List<CabinetOccupancy> selectByPlanId(@Param("planId") Long planId);

    /**
     * 查询某个排班计划涉及的批次ID，用于删除计划时恢复批次状态。
     *
     * @param planId 排班计划ID
     * @return 批次ID列表
     */
    List<Long> selectBatchIdsByPlanId(@Param("planId") Long planId);

    /**
     * 删除某个排班计划下的全部柜位占用记录。
     *
     * @param planId 排班计划ID
     * @return 影响行数
     */
    int deleteByPlanId(@Param("planId") Long planId);
}
