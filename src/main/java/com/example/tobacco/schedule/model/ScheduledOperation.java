package com.example.tobacco.schedule.model;

import java.math.BigDecimal;

/**
 * 求解后的任务结果，仍使用相对计划开始时间的分钟。
 */
public class ScheduledOperation {
    public Long batchId;
    public String batchNo;
    public int routeIndex;
    public int opIndex;

    public String taskType;
    public String taskName;
    public String resourceKey;

    public Long lineId;
    public String lineCode;
    public Long routeId;

    public Long cabinetId;
    public String cabinetCode;
    public Long cabinetGroupId;
    public String cabinetGroupCode;
    public Long cabinetTypeId;
    public String cabinetRole;
    public String occupancyKey;

    public BigDecimal quantityKg;
    public int startMinute;
    public int endMinute;
    public int durationMin;
    public int seqNo;
}
