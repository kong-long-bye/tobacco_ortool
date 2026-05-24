package com.example.tobacco.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 排班任务实体，对应 schedule_task 表。
 */
public class ScheduleTask {
    /** 主键ID。 */
    public Long id;
    /** 排班方案ID。 */
    public Long planId;
    /** 批次ID。 */
    public Long batchId;
    /** 线路ID。 */
    public Long lineId;
    /** 线路编码冗余字段，便于甘特图直接读取。 */
    public String lineCode;
    /** 线路工艺路线ID。 */
    public Long routeId;
    /** 柜位ID。 */
    public Long cabinetId;
    /** 柜位编码冗余字段，便于甘特图直接读取。 */
    public String cabinetCode;
    /** 任务类型：PROCESS、IN_CABINET、STAY_CABINET、OUT_CABINET、CLEAR_CABINET、FEED。 */
    public String taskType;
    /** 任务名称。 */
    public String taskName;
    /** 资源Key，例如 PROCESS:{line}:{step}、CABINET:{cabinetCode}、FEEDER:{cabinetCode}。 */
    public String resourceKey;
    /** 处理数量kg。 */
    public BigDecimal quantityKg;
    /** 开始时间。 */
    public LocalDateTime startTime;
    /** 结束时间。 */
    public LocalDateTime endTime;
    /** 持续时间min。 */
    public Integer durationMin;
    /** 任务顺序号。 */
    public Integer seqNo;
    /** 任务状态：PLANNED、RUNNING、FINISHED。 */
    public String taskStatus;
    /** 创建时间。 */
    public LocalDateTime createdAt;
}
