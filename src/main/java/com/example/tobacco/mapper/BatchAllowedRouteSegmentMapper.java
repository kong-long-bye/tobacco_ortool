package com.example.tobacco.mapper;

import com.example.tobacco.entity.BatchAllowedRouteSegment;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 批次可用线路片段 Mapper。
 */
@Mapper
public interface BatchAllowedRouteSegmentMapper {

    /**
     * 查询批次可用线路片段列表。
     *
     * @param batchId 批次ID，可为空
     * @param lineId 线路ID，可为空
     * @return 线路片段列表
     */
    List<BatchAllowedRouteSegment> selectList(@Param("batchId") Long batchId, @Param("lineId") Long lineId);

    /**
     * 根据主键查询批次可用线路片段。
     *
     * @param id 主键ID
     * @return 线路片段
     */
    BatchAllowedRouteSegment selectById(@Param("id") Long id);

    /**
     * 新增批次可用线路片段。
     *
     * @param item 线路片段
     * @return 影响行数
     */
    int insert(BatchAllowedRouteSegment item);

    /**
     * 根据主键更新批次可用线路片段。
     *
     * @param item 线路片段
     * @return 影响行数
     */
    int updateById(BatchAllowedRouteSegment item);

    /**
     * 根据主键删除批次可用线路片段。
     *
     * @param id 主键ID
     * @return 影响行数
     */
    int deleteById(@Param("id") Long id);
}
