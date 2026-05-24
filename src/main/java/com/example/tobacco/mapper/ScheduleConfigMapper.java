package com.example.tobacco.mapper;

import com.example.tobacco.entity.ProductionBatch;
import com.example.tobacco.schedule.model.RouteStepView;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 排班配置查询 Mapper，用于加载排班算法所需的跨表视图。
 */
@Mapper
public interface ScheduleConfigMapper {

    List<RouteStepView> selectRouteStepViews();

    List<ProductionBatch> selectBatchesByIds(@Param("ids") List<Long> ids);

    List<ProductionBatch> selectBatchesByIdsForUpdate(@Param("ids") List<Long> ids);

    List<ProductionBatch> selectPendingBatches();

    List<ProductionBatch> selectPendingBatchesForUpdate();

    int updateBatchStatus(@Param("batchId") Long batchId, @Param("status") String status);

    int updateBatchStatusByIds(@Param("ids") List<Long> ids, @Param("status") String status);
}
