package com.example.tobacco.dto;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 排班计划生成结果 DTO。
 */
public class ScheduleGenerateResponse {
    /** 排班计划ID。 */
    public Long planId;
    /** 排班计划名称。 */
    public String planName;
    /** 生成的任务数量。 */
    public Integer taskCount;
    /** 计划开始时间。 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    public LocalDateTime startTime;
    /** 计划结束时间。 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    public LocalDateTime endTime;
    /** OR-Tools 目标值。 */
    public Double objectiveValue;
    /** 求解器状态。 */
    public String solverStatus;
    /** 求解耗时ms。 */
    public Long solveTimeMillis;
    /** 按实际首任务开始时间得到的批次顺序。 */
    public List<Long> finalBatchOrder = new ArrayList<>();
}
