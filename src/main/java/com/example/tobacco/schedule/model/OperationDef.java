package com.example.tobacco.schedule.model;

import java.math.BigDecimal;

/**
 * 一个候选路线中的单个可选任务定义。时间单位统一为相对 planStartTime 的分钟。
 */
public class OperationDef {
    /** 批次ID。 */
    public Long batchId;
    /** 批次号。 */
    public String batchNo;
    /** 候选路线索引。 */
    public int routeIndex;
    /** 在该路线内的工序顺序。 */
    public int opIndex;
    /** 全局唯一操作Key。 */
    public String opKey;

    /** PROCESS、IN_CABINET、STAY_CABINET、OUT_CABINET、CLEAR_CABINET、FEED。 */
    public String taskType;
    /** 任务名称。 */
    public String taskName;
    /** 任务使用的资源Key。 */
    public String resourceKey;
    /** 是否把该任务 interval 放入 resourceKey 对应的 NoOverlap。 */
    public boolean useResourceNoOverlap;

    /** 线路信息。 */
    public Long lineId;
    public String lineCode;
    /** line_process_route.id。 */
    public Long routeId;

    /** 柜位信息。 */
    public Long cabinetId;
    public String cabinetCode;
    public Long cabinetGroupId;
    public String cabinetGroupCode;
    public Long cabinetTypeId;
    /** PREMIX、LEAF_STORAGE、SILK_STORAGE。 */
    public String cabinetRole;
    /** 同一次柜位占用的逻辑Key。 */
    public String occupancyKey;

    /** 处理量kg。 */
    public BigDecimal quantityKg;

    /** 是否可变时长；普通工序和入/出/清柜为 false，停留为 true。 */
    public boolean variableDuration;
    /** 最小时长min。 */
    public int minDuration;
    /** 最大时长min。 */
    public int maxDuration;
    /** 标准时长min，仅停留任务使用。 */
    public int standardDuration;
    /** allow_early_out 原始配置。 */
    public boolean allowEarlyOut;

    /** 稳定排序用。 */
    public long deterministicRank;

    public static OperationDef fixed(String taskType,
                                     String taskName,
                                     String resourceKey,
                                     boolean useResourceNoOverlap,
                                     int durationMin) {
        OperationDef def = new OperationDef();
        def.taskType = taskType;
        def.taskName = taskName;
        def.resourceKey = resourceKey;
        def.useResourceNoOverlap = useResourceNoOverlap;
        def.variableDuration = false;
        def.minDuration = durationMin;
        def.maxDuration = durationMin;
        def.standardDuration = durationMin;
        return def;
    }

    public static OperationDef stay(String resourceKey,
                                    int minStayMin,
                                    int standardStayMin,
                                    int maxStayMin,
                                    boolean allowEarlyOut) {
        OperationDef def = new OperationDef();
        def.taskType = "STAY_CABINET";
        def.taskName = "柜内停留";
        def.resourceKey = resourceKey;
        def.useResourceNoOverlap = false;
        def.variableDuration = true;
        def.minDuration = allowEarlyOut ? minStayMin : Math.max(minStayMin, standardStayMin);
        def.maxDuration = maxStayMin;
        def.standardDuration = standardStayMin;
        def.allowEarlyOut = allowEarlyOut;
        return def;
    }

    public int minDurationForModel() {
        return Math.max(0, minDuration);
    }

    public int maxDurationForModel() {
        return Math.max(minDurationForModel(), maxDuration);
    }
}
