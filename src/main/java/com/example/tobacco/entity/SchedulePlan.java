package com.example.tobacco.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 排班方案实体，对应 schedule_plan 表。
 */
public class SchedulePlan {
    /** 主键ID。 */
    public Long id;
    /** 排班方案名称。 */
    public String planName;
    /** 计划开始时间。 */
    public LocalDateTime planStartTime;
    /** 计划结束时间。 */
    public LocalDateTime planEndTime;
    /** 方案状态：DRAFT、SCHEDULING、GENERATED、CONFIRMED。 */
    public String status;
    /** OR-Tools 目标值。 */
    public BigDecimal objectiveValue;
    /** 求解器状态。 */
    public String solverStatus;
    /** 求解耗时ms。 */
    public Long solveTimeMillis;
    /** 备注。 */
    public String remark;
    /** 创建时间。 */
    public LocalDateTime createdAt;
    /** 更新时间。 */
    public LocalDateTime updatedAt;
}
