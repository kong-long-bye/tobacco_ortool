package com.example.tobacco.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 柜位占用实体，对应 cabinet_occupancy 表。
 */
public class CabinetOccupancy {
    /** 主键ID。 */
    public Long id;
    /** 排班方案ID。 */
    public Long planId;
    /** 批次ID。 */
    public Long batchId;
    /** 柜位ID。 */
    public Long cabinetId;
    /** 柜组ID。 */
    public Long cabinetGroupId;
    /** 柜位类型ID。 */
    public Long cabinetTypeId;
    /** 占用数量kg。 */
    public BigDecimal quantityKg;
    /** 开始入柜时间。 */
    public LocalDateTime inStartTime;
    /** 入柜完成时间。 */
    public LocalDateTime inFinishTime;
    /** 最早允许出柜/供丝时间。 */
    public LocalDateTime minOutTime;
    /** 标准出柜/供丝时间。 */
    public LocalDateTime standardOutTime;
    /** 最晚允许出柜/供丝时间。 */
    public LocalDateTime maxOutTime;
    /** 开始出柜/供丝时间。 */
    public LocalDateTime outStartTime;
    /** 出柜/供丝完成时间，不再混用为释放时间。 */
    public LocalDateTime outFinishTime;
    /** 清柜完成后的柜位释放时间。 */
    public LocalDateTime releaseTime;
    /** 占用状态：OCCUPYING、RELEASED。 */
    public String status;
}
