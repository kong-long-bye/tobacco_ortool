package com.example.tobacco.entity;

/**
 * 批次可用线路片段实体，对应 batch_allowed_route_segment 表。
 */
public class BatchAllowedRouteSegment {
    /** 主键ID。 */
    public Long id;
    /** 批次ID。 */
    public Long batchId;
    /** 允许使用的线路ID。 */
    public Long lineId;
    /** 允许片段起点路线ID，空表示线路起点。 */
    public Long startRouteId;
    /** 允许片段终点路线ID，空表示线路终点。 */
    public Long endRouteId;
    /** 备注。 */
    public String remark;
}
