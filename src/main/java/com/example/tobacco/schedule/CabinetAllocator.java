package com.example.tobacco.schedule;

import com.example.tobacco.entity.BatchCabinetRule;
import com.example.tobacco.entity.Cabinet;
import com.example.tobacco.entity.CabinetGroup;
import com.example.tobacco.entity.ProductionBatch;
import com.example.tobacco.schedule.model.CabinetUsagePlan;
import com.example.tobacco.schedule.model.ScheduleConfig;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 柜位分配器，负责从数据库配置的候选柜组/柜位中完整试排并选择最早完成方案。
 */
@Service
public class CabinetAllocator {
    private final TaskDurationCalculator durationCalculator;
    private final CabinetRuleChecker ruleChecker;

    /**
     * 构造函数。
     *
     * @param durationCalculator 时长计算器
     * @param ruleChecker 柜位规则检查器
     */
    public CabinetAllocator(TaskDurationCalculator durationCalculator, CabinetRuleChecker ruleChecker) {
        this.durationCalculator = durationCalculator;
        this.ruleChecker = ruleChecker;
    }

    /**
     * 分配普通柜位：预混柜、储叶柜，任务为入柜、停留、出柜、清柜。
     * 会遍历所有候选柜组和柜位，不会遇到第一个可用柜位就返回。
     *
     * @param batch 批次
     * @param groups 候选柜组
     * @param rule 柜位停留规则
     * @param inputLineId 入线ID
     * @param outputLineId 出线ID
     * @param currentTime 最早入柜时间
     * @param config 排班配置
     * @param timeline 资源时间轴
     * @param lockManager 方向锁管理器
     * @param requireDirectionLock 是否要求按数据库配置应用方向锁
     * @return 柜位占用计划
     */
    public CabinetUsagePlan allocateNormalCabinet(ProductionBatch batch,
                                                  List<CabinetGroup> groups,
                                                  BatchCabinetRule rule,
                                                  Long inputLineId,
                                                  Long outputLineId,
                                                  LocalDateTime currentTime,
                                                  ScheduleConfig config,
                                                  ResourceTimeline timeline,
                                                  CabinetGroupLockManager lockManager,
                                                  boolean requireDirectionLock) {
        ruleChecker.checkStayRule(rule);
        if (groups == null || groups.isEmpty()) {
            throw new IllegalArgumentException("没有可用柜组候选");
        }

        CabinetUsagePlan best = null;
        List<String> failMessages = new ArrayList<>();
        for (CabinetGroup group : groups) {
            try {
                if (!isGroupLineAllowed(group, inputLineId, outputLineId, config)) {
                    continue;
                }
                if (group.fixedOutputLineId != null && outputLineId != null && !group.fixedOutputLineId.equals(outputLineId)) {
                    continue;
                }
                ruleChecker.checkCapacity(batch, group);
                CabinetUsagePlan plan = allocateNormalInSingleGroup(batch, group, rule, outputLineId, currentTime,
                        config, timeline, lockManager, requireDirectionLock);
                if (plan != null && isBetter(plan, best)) {
                    best = plan;
                }
            } catch (Exception e) {
                failMessages.add(group.groupCode + ":" + e.getMessage());
            }
        }

        if (best == null) {
            throw new IllegalArgumentException("没有满足容量、进出线、占用、多批次和方向锁约束的普通柜位。" + String.join("；", failMessages));
        }

        // 只提交最终最优方案，失败试排不会污染正式时间轴和方向锁。
        timeline.addAll(cabinetOccupyResourceKeys(best.group, best.cabinet, config), best.inStart, best.releaseEnd);
        if (requireDirectionLock && config.directionLockEnabled(best.group)) {
            lockManager.addLock(best.group.id, outputLineId, best.inStart, best.outStart, best.releaseEnd);
        }
        return best;
    }

    /**
     * 兼容单柜组调用。
     */
    public CabinetUsagePlan allocateNormalCabinet(ProductionBatch batch,
                                                  CabinetGroup group,
                                                  BatchCabinetRule rule,
                                                  Long outputLineId,
                                                  LocalDateTime currentTime,
                                                  ScheduleConfig config,
                                                  ResourceTimeline timeline,
                                                  CabinetGroupLockManager lockManager,
                                                  boolean useDirectionLock) {
        List<CabinetGroup> groups = new ArrayList<>();
        groups.add(group);
        return allocateNormalCabinet(batch, groups, rule, null, outputLineId, currentTime, config,
                timeline, lockManager, useDirectionLock);
    }

    /**
     * 分配贮丝柜：入贮丝柜、停留、喂丝机供丝、清柜。
     * 会遍历所有候选贮丝柜组和柜位，每个柜位绑定独立喂丝机资源。
     *
     * @param batch 批次
     * @param groups 候选贮丝柜组
     * @param rule 柜位停留规则
     * @param inputLineId 入线ID
     * @param currentTime 最早入柜时间
     * @param config 排班配置
     * @param timeline 资源时间轴
     * @return 柜位占用计划
     */
    public CabinetUsagePlan allocateSilkCabinet(ProductionBatch batch,
                                                List<CabinetGroup> groups,
                                                BatchCabinetRule rule,
                                                Long inputLineId,
                                                LocalDateTime currentTime,
                                                ScheduleConfig config,
                                                ResourceTimeline timeline) {
        ruleChecker.checkStayRule(rule);
        if (groups == null || groups.isEmpty()) {
            throw new IllegalArgumentException("没有可用贮丝柜组候选");
        }

        CabinetUsagePlan best = null;
        List<String> failMessages = new ArrayList<>();
        for (CabinetGroup group : groups) {
            try {
                if (inputLineId != null && !config.canEnter(group.id, inputLineId)) {
                    continue;
                }
                if (group.canSupplyFeeder == null || group.canSupplyFeeder == 0) {
                    continue;
                }
                ruleChecker.checkCapacity(batch, group);
                CabinetUsagePlan plan = allocateSilkInSingleGroup(batch, group, rule, currentTime, config, timeline);
                if (plan != null && isBetter(plan, best)) {
                    best = plan;
                }
            } catch (Exception e) {
                failMessages.add(group.groupCode + ":" + e.getMessage());
            }
        }

        if (best == null) {
            throw new IllegalArgumentException("没有满足容量、入线、柜位、同组多批次和喂丝机约束的贮丝柜位。" + String.join("；", failMessages));
        }

        // 贮丝柜在供丝期间继续被占用，同时具体柜位对应的喂丝机资源被占用。
        timeline.addAll(cabinetOccupyResourceKeys(best.group, best.cabinet, config), best.inStart, best.releaseEnd);
        timeline.add(best.feederResourceKey, best.outStart, best.outEnd);
        return best;
    }

    /**
     * 兼容单柜组调用。
     */
    public CabinetUsagePlan allocateSilkCabinet(ProductionBatch batch,
                                                CabinetGroup group,
                                                BatchCabinetRule rule,
                                                LocalDateTime currentTime,
                                                ScheduleConfig config,
                                                ResourceTimeline timeline) {
        List<CabinetGroup> groups = new ArrayList<>();
        groups.add(group);
        return allocateSilkCabinet(batch, groups, rule, null, currentTime, config, timeline);
    }

    private CabinetUsagePlan allocateNormalInSingleGroup(ProductionBatch batch,
                                                         CabinetGroup group,
                                                         BatchCabinetRule rule,
                                                         Long outputLineId,
                                                         LocalDateTime currentTime,
                                                         ScheduleConfig config,
                                                         ResourceTimeline timeline,
                                                         CabinetGroupLockManager lockManager,
                                                         boolean requireDirectionLock) {
        List<Cabinet> cabinets = new ArrayList<>(config.cabinetsOf(group.id));
        cabinets.sort(Comparator.comparing(c -> c.seqNo == null ? 0 : c.seqNo));
        if (cabinets.isEmpty()) {
            throw new IllegalArgumentException("柜组未配置启用柜位");
        }

        int inDuration = durationCalculator.minuteSpeedDuration(batch.quantityKg, group.inSpeedKgMin);
        int outDuration = durationCalculator.minuteSpeedDuration(batch.quantityKg, group.outSpeedKgMin);
        int clearDuration = group.needCleaning != null && group.needCleaning == 1 && group.clearTimeMin != null
                ? Math.max(0, group.clearTimeMin) : 0;
        int lockDuration = outDuration + clearDuration;

        CabinetUsagePlan best = null;
        for (Cabinet cabinet : cabinets) {
            CabinetUsagePlan plan = tryNormalCabinet(group, rule, cabinet, outputLineId, currentTime,
                    config, timeline, lockManager, inDuration, outDuration, clearDuration, lockDuration,
                    requireDirectionLock);
            if (plan != null && isBetter(plan, best)) {
                best = plan;
            }
        }
        return best;
    }

    private CabinetUsagePlan allocateSilkInSingleGroup(ProductionBatch batch,
                                                       CabinetGroup group,
                                                       BatchCabinetRule rule,
                                                       LocalDateTime currentTime,
                                                       ScheduleConfig config,
                                                       ResourceTimeline timeline) {
        List<Cabinet> cabinets = new ArrayList<>(config.cabinetsOf(group.id));
        cabinets.sort(Comparator.comparing(c -> c.seqNo == null ? 0 : c.seqNo));
        if (cabinets.isEmpty()) {
            throw new IllegalArgumentException("贮丝柜组未配置启用柜位");
        }

        int inDuration = durationCalculator.minuteSpeedDuration(batch.quantityKg, group.inSpeedKgMin);
        int feedDuration = durationCalculator.minuteSpeedDuration(batch.quantityKg, group.feederSpeedKgMin);
        int clearDuration = group.needCleaning != null && group.needCleaning == 1 && group.clearTimeMin != null
                ? Math.max(0, group.clearTimeMin) : 0;

        CabinetUsagePlan best = null;
        for (Cabinet cabinet : cabinets) {
            CabinetUsagePlan plan = trySilkCabinet(group, rule, cabinet, currentTime, config, timeline,
                    inDuration, feedDuration, clearDuration);
            if (plan != null && isBetter(plan, best)) {
                best = plan;
            }
        }
        return best;
    }

    /**
     * 对单个普通柜位进行试排。
     */
    private CabinetUsagePlan tryNormalCabinet(CabinetGroup group,
                                              BatchCabinetRule rule,
                                              Cabinet cabinet,
                                              Long outputLineId,
                                              LocalDateTime currentTime,
                                              ScheduleConfig config,
                                              ResourceTimeline timeline,
                                              CabinetGroupLockManager lockManager,
                                              int inDuration,
                                              int outDuration,
                                              int clearDuration,
                                              int lockDuration,
                                              boolean requireDirectionLock) {
        List<String> occupyKeys = cabinetOccupyResourceKeys(group, cabinet, config);
        LocalDateTime cursor = currentTime;
        for (int i = 0; i < 500; i++) {
            int standardBlockDuration = inDuration + rule.standardStayMin + outDuration + clearDuration;
            LocalDateTime inStart = timeline.findEarliestAvailable(occupyKeys, cursor, standardBlockDuration);
            LocalDateTime inEnd = inStart.plusMinutes(inDuration);
            LocalDateTime minOut = inEnd.plusMinutes(rule.minStayMin);
            LocalDateTime standardOut = inEnd.plusMinutes(rule.standardStayMin);
            LocalDateTime maxOut = inEnd.plusMinutes(rule.maxStayMin);
            LocalDateTime outStart = standardOut;
            if (requireDirectionLock && config.directionLockEnabled(group)) {
                outStart = lockManager.findEarliestAllowed(group.id, outputLineId, standardOut, lockDuration);
            }
            if (outStart.isBefore(minOut)) {
                outStart = minOut;
            }
            if (outStart.isAfter(maxOut)) {
                cursor = outStart.minusMinutes(rule.standardStayMin + inDuration);
                if (!cursor.isAfter(inStart)) {
                    cursor = inStart.plusMinutes(1);
                }
                continue;
            }
            LocalDateTime outEnd = outStart.plusMinutes(outDuration);
            LocalDateTime releaseEnd = outEnd.plusMinutes(clearDuration);
            if (timeline.isAllAvailable(occupyKeys, inStart, releaseEnd)) {
                CabinetUsagePlan plan = buildPlan(group, cabinet, inStart, inEnd, minOut, standardOut, maxOut,
                        outStart, outEnd, releaseEnd, inDuration, outDuration, clearDuration, false, null);
                return plan;
            }
            LocalDateTime next = timeline.nextConflictEnd(occupyKeys, inStart, releaseEnd);
            cursor = next == null || !next.isAfter(inStart) ? inStart.plusMinutes(1) : next;
        }
        return null;
    }

    /**
     * 对单个贮丝柜进行试排。
     */
    private CabinetUsagePlan trySilkCabinet(CabinetGroup group,
                                            BatchCabinetRule rule,
                                            Cabinet cabinet,
                                            LocalDateTime currentTime,
                                            ScheduleConfig config,
                                            ResourceTimeline timeline,
                                            int inDuration,
                                            int feedDuration,
                                            int clearDuration) {
        List<String> occupyKeys = cabinetOccupyResourceKeys(group, cabinet, config);
        String feederKey = feederResourceKey(cabinet, group);
        LocalDateTime cursor = currentTime;
        for (int i = 0; i < 500; i++) {
            int standardBlockDuration = inDuration + rule.standardStayMin + feedDuration + clearDuration;
            LocalDateTime inStart = timeline.findEarliestAvailable(occupyKeys, cursor, standardBlockDuration);
            LocalDateTime inEnd = inStart.plusMinutes(inDuration);
            LocalDateTime minFeed = inEnd.plusMinutes(rule.minStayMin);
            LocalDateTime standardFeed = inEnd.plusMinutes(rule.standardStayMin);
            LocalDateTime maxFeed = inEnd.plusMinutes(rule.maxStayMin);
            LocalDateTime feedStart = timeline.findEarliestAvailable(feederKey, standardFeed, feedDuration);
            if (feedStart.isBefore(minFeed)) {
                feedStart = minFeed;
            }
            if (feedStart.isAfter(maxFeed)) {
                // 当前柜位对应的喂丝机太忙导致超过最大停留时间，则后移入柜，让标准供丝时间贴近该喂丝机空档。
                cursor = feedStart.minusMinutes(rule.standardStayMin + inDuration);
                if (!cursor.isAfter(inStart)) {
                    cursor = inStart.plusMinutes(1);
                }
                continue;
            }
            LocalDateTime feedEnd = feedStart.plusMinutes(feedDuration);
            LocalDateTime releaseEnd = feedEnd.plusMinutes(clearDuration);
            if (timeline.isAllAvailable(occupyKeys, inStart, releaseEnd)
                    && timeline.isAvailable(feederKey, feedStart, feedEnd)) {
                return buildPlan(group, cabinet, inStart, inEnd, minFeed, standardFeed, maxFeed,
                        feedStart, feedEnd, releaseEnd, inDuration, feedDuration, clearDuration, true, feederKey);
            }
            LocalDateTime occupyConflictEnd = timeline.nextConflictEnd(occupyKeys, inStart, releaseEnd);
            LocalDateTime feederConflictEnd = timeline.nextConflictEnd(feederKey, feedStart, feedEnd);
            LocalDateTime next = max(occupyConflictEnd, feederConflictEnd);
            cursor = next == null || !next.isAfter(inStart) ? inStart.plusMinutes(1) : next;
        }
        return null;
    }

    private CabinetUsagePlan buildPlan(CabinetGroup group,
                                       Cabinet cabinet,
                                       LocalDateTime inStart,
                                       LocalDateTime inEnd,
                                       LocalDateTime minOut,
                                       LocalDateTime standardOut,
                                       LocalDateTime maxOut,
                                       LocalDateTime outStart,
                                       LocalDateTime outEnd,
                                       LocalDateTime releaseEnd,
                                       int inDuration,
                                       int outDuration,
                                       int clearDuration,
                                       boolean feedMode,
                                       String feederKey) {
        CabinetUsagePlan plan = new CabinetUsagePlan();
        plan.group = group;
        plan.cabinet = cabinet;
        plan.inStart = inStart;
        plan.inEnd = inEnd;
        plan.minOutStart = minOut;
        plan.standardOutStart = standardOut;
        plan.maxOutStart = maxOut;
        plan.outStart = outStart;
        plan.outEnd = outEnd;
        plan.releaseEnd = releaseEnd;
        plan.inDurationMin = inDuration;
        plan.stayDurationMin = (int) java.time.Duration.between(inEnd, outStart).toMinutes();
        plan.outDurationMin = outDuration;
        plan.clearDurationMin = clearDuration;
        plan.feedMode = feedMode;
        plan.feederResourceKey = feederKey;
        return plan;
    }

    private boolean isBetter(CabinetUsagePlan plan, CabinetUsagePlan best) {
        if (plan == null) {
            return false;
        }
        if (best == null) {
            return true;
        }
        if (!plan.releaseEnd.equals(best.releaseEnd)) {
            return plan.releaseEnd.isBefore(best.releaseEnd);
        }
        if (!plan.outEnd.equals(best.outEnd)) {
            return plan.outEnd.isBefore(best.outEnd);
        }
        if (!plan.inStart.equals(best.inStart)) {
            return plan.inStart.isBefore(best.inStart);
        }
        Integer planSeq = plan.cabinet.seqNo == null ? 0 : plan.cabinet.seqNo;
        Integer bestSeq = best.cabinet.seqNo == null ? 0 : best.cabinet.seqNo;
        return planSeq < bestSeq;
    }

    private boolean isGroupLineAllowed(CabinetGroup group, Long inputLineId, Long outputLineId, ScheduleConfig config) {
        if (inputLineId != null && !config.canEnter(group.id, inputLineId)) {
            return false;
        }
        if (outputLineId != null && !config.canExit(group.id, outputLineId)) {
            return false;
        }
        return true;
    }

    private List<String> cabinetOccupyResourceKeys(CabinetGroup group, Cabinet cabinet, ScheduleConfig config) {
        List<String> keys = new ArrayList<>();
        keys.add(cabinetResourceKey(cabinet));
        if (!config.allowMultiBatchInGroup(group)) {
            keys.add(cabinetGroupResourceKey(group));
        }
        return keys;
    }

    private LocalDateTime max(LocalDateTime a, LocalDateTime b) {
        if (a == null) {
            return b;
        }
        if (b == null) {
            return a;
        }
        return a.isAfter(b) ? a : b;
    }

    /**
     * 生成柜位资源Key。
     *
     * @param cabinet 柜位
     * @return 柜位资源Key
     */
    public String cabinetResourceKey(Cabinet cabinet) {
        return "CABINET:" + cabinet.cabinetCode;
    }

    /**
     * 生成柜组互斥资源Key。仅当数据库配置不允许同组多批次时使用。
     *
     * @param group 柜组
     * @return 柜组资源Key
     */
    public String cabinetGroupResourceKey(CabinetGroup group) {
        return "CABINET_GROUP:" + group.id;
    }

    /**
     * 获取具体贮丝柜位绑定的喂丝机资源Key。
     * 优先使用柜位编码；极端情况下柜位编码缺失时，退化为柜组编码。
     *
     * @param cabinet 柜位
     * @param group 柜组
     * @return 喂丝机资源Key
     */
    public String feederResourceKey(Cabinet cabinet, CabinetGroup group) {
        if (cabinet != null && cabinet.cabinetCode != null && !cabinet.cabinetCode.trim().isEmpty()) {
            return "FEEDER:" + cabinet.cabinetCode.trim();
        }
        return "FEEDER:" + group.groupCode;
    }
}
