package com.example.tobacco.schedule.model;

import com.example.tobacco.entity.ProductionBatch;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 一个参与全局排产的批次作业。
 */
public class BatchJob {
    public ProductionBatch batch;
    public Long batchId;
    public String batchNo;
    public LocalDateTime dueTime;
    public Integer dueMinute;
    /** routeCandidateBuilder 生成的原始候选路线数量，未展开到具体柜位。 */
    public int rawCandidateCount;

    /** 候选路线展开时被过滤/拒绝的具体原因。 */
    public List<RouteRejectReason> rejectReasons = new ArrayList<>();

    public List<RoutePlan> routePlans = new ArrayList<>();
}
