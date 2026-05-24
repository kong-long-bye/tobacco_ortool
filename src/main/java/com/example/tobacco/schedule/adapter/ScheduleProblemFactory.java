package com.example.tobacco.schedule.adapter;

import com.example.tobacco.entity.BatchAllowedRouteSegment;
import com.example.tobacco.entity.BatchCabinetRule;
import com.example.tobacco.entity.Cabinet;
import com.example.tobacco.entity.CabinetGroup;
import com.example.tobacco.entity.CabinetType;
import com.example.tobacco.entity.ProductionBatch;
import com.example.tobacco.mapper.BatchAllowedRouteSegmentMapper;
import com.example.tobacco.schedule.RouteCandidateBuilder;
import com.example.tobacco.schedule.RouteTaskBuilder;
import com.example.tobacco.schedule.ScheduleConfigLoader;
import com.example.tobacco.schedule.TaskDurationCalculator;
import com.example.tobacco.schedule.model.BatchJob;
import com.example.tobacco.schedule.model.OperationDef;
import com.example.tobacco.schedule.model.RouteCandidate;
import com.example.tobacco.schedule.model.RouteGraph;
import com.example.tobacco.schedule.model.RoutePlan;
import com.example.tobacco.schedule.model.RouteRejectReason;
import com.example.tobacco.schedule.model.RouteStepView;
import com.example.tobacco.schedule.model.ScheduleConfig;
import com.example.tobacco.schedule.model.ScheduleProblem;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 从数据库配置、批次、候选路线、柜位规则构建 OR-Tools 输入模型。
 */
@Service
public class ScheduleProblemFactory {
    private final ScheduleConfigLoader configLoader;
    private final RouteCandidateBuilder routeCandidateBuilder;
    private final RouteTaskBuilder routeTaskBuilder;
    private final TaskDurationCalculator durationCalculator;
    private final BatchAllowedRouteSegmentMapper segmentMapper;

    public ScheduleProblemFactory(ScheduleConfigLoader configLoader,
                                  RouteCandidateBuilder routeCandidateBuilder,
                                  RouteTaskBuilder routeTaskBuilder,
                                  TaskDurationCalculator durationCalculator,
                                  BatchAllowedRouteSegmentMapper segmentMapper) {
        this.configLoader = configLoader;
        this.routeCandidateBuilder = routeCandidateBuilder;
        this.routeTaskBuilder = routeTaskBuilder;
        this.durationCalculator = durationCalculator;
        this.segmentMapper = segmentMapper;
    }

    public ScheduleProblem build(String planName,
                                 LocalDateTime planStartTime,
                                 List<ProductionBatch> inputBatches,
                                 ScheduleConfig config,
                                 RouteGraph graph) {
        return buildInternal(planName, planStartTime, inputBatches, config, graph, false);
    }

    /**
     * 只构建并保留候选路线，不调用 OR-Tools，不落库。
     *
     * <p>和 build 的区别是：即使某个批次最终没有完整候选路线，也不会立即抛错，
     * 而是把具体拒绝原因放入 BatchJob.rejectReasons，便于导出调试文件。</p>
     */
    public ScheduleProblem buildCandidatePreview(String planName,
                                                 LocalDateTime planStartTime,
                                                 List<ProductionBatch> inputBatches,
                                                 ScheduleConfig config,
                                                 RouteGraph graph) {
        return buildInternal(planName, planStartTime, inputBatches, config, graph, true);
    }

    private ScheduleProblem buildInternal(String planName,
                                          LocalDateTime planStartTime,
                                          List<ProductionBatch> inputBatches,
                                          ScheduleConfig config,
                                          RouteGraph graph,
                                          boolean previewMode) {
        if (planStartTime == null) {
            throw new IllegalArgumentException("planStartTime不能为空");
        }
        ScheduleProblem problem = new ScheduleProblem();
        problem.planName = planName;
        problem.planStartTime = planStartTime;

        List<ProductionBatch> batches = new ArrayList<>(inputBatches == null ? new ArrayList<>() : inputBatches);
        batches.sort(Comparator.comparing((ProductionBatch b) -> b.id == null ? Long.MAX_VALUE : b.id));
        if (batches.isEmpty()) {
            throw new IllegalArgumentException("没有可排班的批次");
        }

        Set<Long> seen = new HashSet<>();
        for (ProductionBatch batch : batches) {
            if (batch.id == null || !seen.add(batch.id)) {
                throw new IllegalArgumentException("batchIds 中存在空值或重复批次ID：" + batch.id);
            }
            BatchJob job;
            try {
                job = buildJob(batch, planStartTime, config, graph, previewMode);
            } catch (IllegalArgumentException ex) {
                if (!previewMode) {
                    throw ex;
                }
                job = new BatchJob();
                job.batch = batch;
                job.batchId = batch.id;
                job.batchNo = batch.batchNo;
                job.dueTime = resolveDueTime(batch);
                if (job.dueTime != null) {
                    job.dueMinute = Math.toIntExact(Math.max(0, Duration.between(planStartTime, job.dueTime).toMinutes()));
                }
                job.rejectReasons.add(newReject(batch, "BUILD_JOB", null, null, null, null, null, null, null, ex.getMessage()));
            }
            problem.batchJobs.add(job);
        }
        problem.horizonMinutes = estimateHorizon(problem);
        return problem;
    }

    private BatchJob buildJob(ProductionBatch batch,
                              LocalDateTime planStartTime,
                              ScheduleConfig config,
                              RouteGraph graph,
                              boolean previewMode) {
        if (batch.quantityKg == null || batch.quantityKg.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("批次" + batch.batchNo + "数量必须大于0");
        }
        BatchJob job = new BatchJob();
        job.batch = batch;
        job.batchId = batch.id;
        job.batchNo = batch.batchNo;
        job.dueTime = resolveDueTime(batch);
        if (job.dueTime != null) {
            job.dueMinute = Math.toIntExact(Math.max(0, Duration.between(planStartTime, job.dueTime).toMinutes()));
        }

        Map<Long, BatchCabinetRule> rules = configLoader.loadBatchCabinetRules(batch.id);
        Map<Long, List<BatchAllowedRouteSegment>> customSegments = loadCustomSegments(batch, config);
        List<RouteCandidate> candidates = routeCandidateBuilder.build(batch, config, graph);
        candidates.sort(candidateComparator());
        job.rawCandidateCount = candidates.size();
        if (candidates.isEmpty()) {
            job.rejectReasons.add(newReject(batch, "RAW_ROUTE_CANDIDATE", null, null, null, null, null, null, null,
                    "routeCandidateBuilder没有生成任何原始候选路线，请检查 route_mode、柜组进出线、固定出线配置"));
            if (!previewMode) {
                throw new IllegalArgumentException("批次" + batch.batchNo + "没有可用候选路线，请检查 route_mode、柜组进出线、固定出线配置");
            }
            return job;
        }

        List<String> skipped = new ArrayList<>();
        for (RouteCandidate candidate : candidates) {
            int before = job.routePlans.size();
            try {
                expandCandidate(job, candidate, rules, customSegments, config, graph);
            } catch (IllegalArgumentException ex) {
                skipped.add(candidate.routeName + "：" + ex.getMessage());
                job.rejectReasons.add(newReject(batch, "EXPAND_CANDIDATE", candidate, null, null, null, null, null, null, ex.getMessage()));
            }
            if (job.routePlans.size() == before) {
                // expandCandidate 内部会记录具体柜组/柜位拒绝原因；这里不额外补泛泛原因。
            }
        }
        job.routePlans.sort(routePlanComparator());
        for (int i = 0; i < job.routePlans.size(); i++) {
            RoutePlan route = job.routePlans.get(i);
            route.routeIndex = i;
            route.tieBreakerPenalty = i;
            for (OperationDef op : route.operations) {
                op.routeIndex = i;
                op.opKey = "B" + batch.id + "_R" + i + "_O" + op.opIndex;
            }
        }
        if (job.routePlans.isEmpty()) {
            String detail = !job.rejectReasons.isEmpty()
                    ? firstRejectMessages(job.rejectReasons)
                    : String.join("；", skipped);
            if (!previewMode) {
                throw new IllegalArgumentException("批次" + batch.batchNo + "没有满足容量、停留、进出线、CUSTOM片段约束的完整候选路线。" + detail);
            }
        }
        return job;
    }

    private void expandCandidate(BatchJob job,
                                 RouteCandidate candidate,
                                 Map<Long, BatchCabinetRule> rules,
                                 Map<Long, List<BatchAllowedRouteSegment>> customSegments,
                                 ScheduleConfig config,
                                 RouteGraph graph) {
        List<RouteStepView> frontSteps;
        List<RouteStepView> middleSteps;
        List<RouteStepView> rearSteps;
        try {
            frontSteps = routeTaskBuilder.buildFrontSteps(graph, candidate);
            middleSteps = routeTaskBuilder.buildMiddleSteps(graph, candidate);
            rearSteps = routeTaskBuilder.buildRearSteps(graph, candidate);
            validateCustomSegments(job.batch, customSegments, frontSteps, middleSteps, rearSteps, config);
        } catch (IllegalArgumentException ex) {
            job.rejectReasons.add(newReject(job.batch, "CUSTOM_OR_ROUTE_STEP", candidate, null, null, null, null, null, null, ex.getMessage()));
            return;
        }

        BatchCabinetRule premixRule;
        List<Cabinet> premixCabinets;
        try {
            premixRule = requiredRule(job.batch, candidate.premixGroup, rules, config, "预混柜");
            premixCabinets = usableCabinets(candidate.premixGroup, config);
        } catch (IllegalArgumentException ex) {
            job.rejectReasons.add(newReject(job.batch, "PREMIX_GROUP", candidate, null, null, null, null, null, null, ex.getMessage()));
            return;
        }

        List<CabinetGroup> leafGroups = sortedGroups(candidate.leafStorageGroups);
        List<CabinetGroup> silkGroups = sortedGroups(candidate.silkStorageGroups);

        for (Cabinet premixCabinet : premixCabinets) {
            try {
                ensureCapacity(job.batch, candidate.premixGroup, premixCabinet);
            } catch (IllegalArgumentException ex) {
                job.rejectReasons.add(newReject(job.batch, "PREMIX_CABINET", candidate, premixCabinet, null, null, null, null, null, ex.getMessage()));
                continue;
            }
            for (CabinetGroup leafGroup : leafGroups) {
                BatchCabinetRule leafRule;
                List<Cabinet> leafCabinets;
                try {
                    leafRule = requiredRule(job.batch, leafGroup, rules, config, "储叶柜");
                    ensureLineAllowed(leafGroup, candidate.middleLineId, candidate.rearLineId, config);
                    leafCabinets = usableCabinets(leafGroup, config);
                } catch (IllegalArgumentException ex) {
                    job.rejectReasons.add(newReject(job.batch, "LEAF_GROUP", candidate, premixCabinet, leafGroup, null, null, null, null, ex.getMessage()));
                    continue;
                }
                for (Cabinet leafCabinet : leafCabinets) {
                    try {
                        ensureCapacity(job.batch, leafGroup, leafCabinet);
                    } catch (IllegalArgumentException ex) {
                        job.rejectReasons.add(newReject(job.batch, "LEAF_CABINET", candidate, premixCabinet, leafGroup, leafCabinet, null, null, null, ex.getMessage()));
                        continue;
                    }
                    for (CabinetGroup silkGroup : silkGroups) {
                        BatchCabinetRule silkRule;
                        List<Cabinet> silkCabinets;
                        try {
                            silkRule = requiredRule(job.batch, silkGroup, rules, config, "贮丝柜");
                            ensureLineAllowed(silkGroup, candidate.rearLineId, null, config);
                            ensureSilkFeeder(silkGroup);
                            silkCabinets = usableCabinets(silkGroup, config);
                        } catch (IllegalArgumentException ex) {
                            job.rejectReasons.add(newReject(job.batch, "SILK_GROUP", candidate, premixCabinet, leafGroup, leafCabinet, silkGroup, null, null, ex.getMessage()));
                            continue;
                        }
                        for (Cabinet silkCabinet : silkCabinets) {
                            try {
                                ensureCapacity(job.batch, silkGroup, silkCabinet);
                                RoutePlan plan = buildConcreteRoute(job.batch, candidate, frontSteps, middleSteps, rearSteps,
                                        candidate.premixGroup, premixCabinet, premixRule,
                                        leafGroup, leafCabinet, leafRule,
                                        silkGroup, silkCabinet, silkRule,
                                        config);
                                job.routePlans.add(plan);
                            } catch (IllegalArgumentException ex) {
                                job.rejectReasons.add(newReject(job.batch, "SILK_CABINET_OR_BUILD_ROUTE", candidate, premixCabinet, leafGroup, leafCabinet, silkGroup, silkCabinet, null, ex.getMessage()));
                            }
                        }
                    }
                }
            }
        }
    }

    private RouteRejectReason newReject(ProductionBatch batch,
                                        String stage,
                                        RouteCandidate candidate,
                                        Cabinet premixCabinet,
                                        CabinetGroup leafGroup,
                                        Cabinet leafCabinet,
                                        CabinetGroup silkGroup,
                                        Cabinet silkCabinet,
                                        CabinetGroup unusedGroup,
                                        String reason) {
        return new RouteRejectReason(
                batch == null ? null : batch.batchNo,
                stage,
                candidate == null ? null : candidate.routeName,
                candidate == null || candidate.premixGroup == null ? null : candidate.premixGroup.groupCode,
                premixCabinet == null ? null : premixCabinet.cabinetCode,
                leafGroup == null ? null : leafGroup.groupCode,
                leafCabinet == null ? null : leafCabinet.cabinetCode,
                silkGroup == null ? null : silkGroup.groupCode,
                silkCabinet == null ? null : silkCabinet.cabinetCode,
                reason
        );
    }

    private String firstRejectMessages(List<RouteRejectReason> reasons) {
        if (reasons == null || reasons.isEmpty()) {
            return "";
        }
        int limit = Math.min(20, reasons.size());
        List<String> rows = new ArrayList<>();
        for (int i = 0; i < limit; i++) {
            rows.add(reasons.get(i).toString());
        }
        if (reasons.size() > limit) {
            rows.add("... 还有" + (reasons.size() - limit) + "条拒绝原因，可调用候选线路导出接口查看完整CSV");
        }
        return String.join("；", rows);
    }

    private RoutePlan buildConcreteRoute(ProductionBatch batch,
                                         RouteCandidate candidate,
                                         List<RouteStepView> frontSteps,
                                         List<RouteStepView> middleSteps,
                                         List<RouteStepView> rearSteps,
                                         CabinetGroup premixGroup,
                                         Cabinet premixCabinet,
                                         BatchCabinetRule premixRule,
                                         CabinetGroup leafGroup,
                                         Cabinet leafCabinet,
                                         BatchCabinetRule leafRule,
                                         CabinetGroup silkGroup,
                                         Cabinet silkCabinet,
                                         BatchCabinetRule silkRule,
                                         ScheduleConfig config) {
        RoutePlan plan = new RoutePlan();
        plan.frontLineId = candidate.frontLineId;
        plan.frontLineCode = candidate.frontLineCode;
        plan.middleLineId = candidate.middleLineId;
        plan.middleLineCode = candidate.middleLineCode;
        plan.rearLineId = candidate.rearLineId;
        plan.rearLineCode = candidate.rearLineCode;
        plan.crossLinePenalty = lineChange(candidate.frontLineId, candidate.middleLineId) + lineChange(candidate.middleLineId, candidate.rearLineId);
        plan.routeName = candidate.frontLineCode + "前段 -> 预混柜" + premixCabinet.cabinetCode
                + " -> " + candidate.middleLineCode + "中段 -> 储叶柜" + leafCabinet.cabinetCode
                + " -> " + candidate.rearLineCode + "后段 -> 贮丝柜" + silkCabinet.cabinetCode;

        appendProcessSteps(plan, batch, frontSteps);
        appendCabinetUse(plan, batch, "PREMIX", "预混柜", premixGroup, premixCabinet, premixRule,
                candidate.frontLineId, candidate.frontLineCode, candidate.middleLineId, candidate.middleLineCode, false, config);
        appendProcessSteps(plan, batch, middleSteps);
        appendCabinetUse(plan, batch, "LEAF_STORAGE", "储叶柜", leafGroup, leafCabinet, leafRule,
                candidate.middleLineId, candidate.middleLineCode, candidate.rearLineId, candidate.rearLineCode, false, config);
        appendProcessSteps(plan, batch, rearSteps);
        appendCabinetUse(plan, batch, "SILK_STORAGE", "贮丝柜", silkGroup, silkCabinet, silkRule,
                candidate.rearLineId, candidate.rearLineCode, null, null, true, config);
        for (int i = 0; i < plan.operations.size(); i++) {
            OperationDef op = plan.operations.get(i);
            op.opIndex = i;
            op.batchId = batch.id;
            op.batchNo = batch.batchNo;
            op.quantityKg = batch.quantityKg;
            op.deterministicRank = i;
        }
        return plan;
    }

    private void appendProcessSteps(RoutePlan plan, ProductionBatch batch, List<RouteStepView> steps) {
        for (RouteStepView step : steps) {
            int duration = durationCalculator.processDuration(batch.quantityKg, step.capacityKgPerHour);
            String resourceKey = "PROCESS:" + step.lineCode + ":" + step.stepName;
            OperationDef op = OperationDef.fixed("PROCESS", step.stepName, resourceKey, true, duration);
            op.lineId = step.lineId;
            op.lineCode = step.lineCode;
            op.routeId = step.routeId;
            plan.operations.add(op);
        }
    }

    private void appendCabinetUse(RoutePlan plan,
                                  ProductionBatch batch,
                                  String role,
                                  String roleName,
                                  CabinetGroup group,
                                  Cabinet cabinet,
                                  BatchCabinetRule rule,
                                  Long inputLineId,
                                  String inputLineCode,
                                  Long outputLineId,
                                  String outputLineCode,
                                  boolean feederMode,
                                  ScheduleConfig config) {
        checkStayRule(batch, rule, roleName);
        String cabinetKey = "CABINET:" + cabinet.cabinetCode;
        String occupancyKey = batch.id + ":" + role + ":" + cabinet.id + ":" + plan.cabinetUses.size();
        boolean allowEarlyOut = rule.allowEarlyOut != null && rule.allowEarlyOut == 1;

        int inDuration = durationCalculator.minuteSpeedDuration(batch.quantityKg, group.inSpeedKgMin);
        int outOrFeedDuration = feederMode
                ? durationCalculator.minuteSpeedDuration(batch.quantityKg, group.feederSpeedKgMin)
                : durationCalculator.minuteSpeedDuration(batch.quantityKg, group.outSpeedKgMin);
        // 只有数据库明确 need_cleaning=1 且 clear_time_min>0 时，清柜才进入 OR-Tools 模型。
        // need_cleaning=0 时，柜位释放时间就是出柜/喂丝完成时间，不能再额外占用清柜时间。
        boolean needCleaning = group.needCleaning != null && group.needCleaning == 1;
        int clearDuration = needCleaning && group.clearTimeMin != null ? Math.max(0, group.clearTimeMin) : 0;

        OperationDef in = OperationDef.fixed("IN_CABINET", "入" + roleName, cabinetKey, false, inDuration);
        OperationDef stay = OperationDef.stay(cabinetKey, rule.minStayMin, rule.standardStayMin, rule.maxStayMin, allowEarlyOut);
        stay.taskName = roleName + "停留";
        OperationDef outOrFeed = feederMode
                ? OperationDef.fixed("FEED", "喂丝", "FEEDER:" + cabinet.cabinetCode, true, outOrFeedDuration)
                : OperationDef.fixed("OUT_CABINET", "出" + roleName, cabinetKey, false, outOrFeedDuration);
        OperationDef clear = clearDuration > 0
                ? OperationDef.fixed("CLEAR_CABINET", "清" + roleName, cabinetKey, false, clearDuration)
                : null;

        List<OperationDef> ops = new ArrayList<>();
        ops.add(in);
        ops.add(stay);
        ops.add(outOrFeed);
        if (clear != null) {
            ops.add(clear);
        }
        for (OperationDef op : ops) {
            op.lineId = feederMode ? null : ("IN_CABINET".equals(op.taskType) ? inputLineId : outputLineId);
            op.lineCode = feederMode ? null : ("IN_CABINET".equals(op.taskType) ? inputLineCode : outputLineCode);
            op.cabinetId = cabinet.id;
            op.cabinetCode = cabinet.cabinetCode;
            op.cabinetGroupId = group.id;
            op.cabinetGroupCode = group.groupCode;
            op.cabinetTypeId = group.cabinetTypeId;
            op.cabinetRole = role;
            op.occupancyKey = occupancyKey;
        }
        in.lineId = inputLineId;
        in.lineCode = inputLineCode;
        outOrFeed.lineId = feederMode ? null : outputLineId;
        outOrFeed.lineCode = feederMode ? null : outputLineCode;
        if (clear != null) {
            clear.lineId = null;
            clear.lineCode = null;
        }

        plan.operations.add(in);
        plan.operations.add(stay);
        plan.operations.add(outOrFeed);
        if (clear != null) {
            plan.operations.add(clear);
        }

        RoutePlan.CabinetUse use = new RoutePlan.CabinetUse();
        use.occupancyKey = occupancyKey;
        use.cabinetRole = role;
        use.cabinetTypeId = group.cabinetTypeId;
        use.cabinetGroupId = group.id;
        use.cabinetGroupCode = group.groupCode;
        use.cabinetId = cabinet.id;
        use.cabinetCode = cabinet.cabinetCode;
        use.inputLineId = inputLineId;
        use.inputLineCode = inputLineCode;
        use.outputLineId = outputLineId;
        use.outputLineCode = outputLineCode;
        use.feederMode = feederMode;
        use.groupAllowMultiBatch = config.allowMultiBatchInGroup(group);
        use.directionLockEnabled = !feederMode && config.directionLockEnabled(group);
        use.minStayMin = rule.minStayMin;
        use.standardStayMin = rule.standardStayMin;
        use.maxStayMin = rule.maxStayMin;
        use.allowEarlyOut = allowEarlyOut;
        use.inOperation = in;
        use.stayOperation = stay;
        use.outOrFeedOperation = outOrFeed;
        use.clearOperation = clear == null ? outOrFeed : clear;
        plan.cabinetUses.add(use);
    }

    private void ensureLineAllowed(CabinetGroup group, Long inputLineId, Long outputLineId, ScheduleConfig config) {
        if (inputLineId != null && !config.canEnter(group.id, inputLineId)) {
            throw new IllegalArgumentException("柜组" + group.groupCode + "不允许从线路" + inputLineId + "入柜");
        }
        if (outputLineId != null && !config.canExit(group.id, outputLineId)) {
            throw new IllegalArgumentException("柜组" + group.groupCode + "不允许出到线路" + outputLineId);
        }
        if (group.fixedOutputLineId != null && outputLineId != null && !group.fixedOutputLineId.equals(outputLineId)) {
            throw new IllegalArgumentException("柜组" + group.groupCode + "固定出线" + group.fixedOutputLineId + "，候选出线为" + outputLineId);
        }
    }

    private void ensureSilkFeeder(CabinetGroup group) {
        if (group.canSupplyFeeder == null || group.canSupplyFeeder != 1) {
            throw new IllegalArgumentException("贮丝柜组" + group.groupCode + "未配置可供给喂丝机");
        }
        if (group.feederSpeedKgMin == null || group.feederSpeedKgMin.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("贮丝柜组" + group.groupCode + "喂丝机速度未配置");
        }
    }

    private BatchCabinetRule requiredRule(ProductionBatch batch,
                                          CabinetGroup group,
                                          Map<Long, BatchCabinetRule> rules,
                                          ScheduleConfig config,
                                          String roleName) {
        BatchCabinetRule rule = rules.get(group.cabinetTypeId);
        if (rule == null || (rule.required != null && rule.required == 0)) {
            CabinetType type = config.cabinetTypeById.get(group.cabinetTypeId);
            String typeCode = type == null ? String.valueOf(group.cabinetTypeId) : type.typeCode;
            throw new IllegalArgumentException("批次" + batch.batchNo + "缺少" + roleName + "(" + typeCode + ")停留规则");
        }
        return rule;
    }

    private void checkStayRule(ProductionBatch batch, BatchCabinetRule rule, String roleName) {
        if (rule.minStayMin == null || rule.standardStayMin == null || rule.maxStayMin == null) {
            throw new IllegalArgumentException("批次" + batch.batchNo + roleName + "停留时间上下限配置不完整");
        }
        if (rule.minStayMin < 0 || rule.standardStayMin < 0 || rule.maxStayMin < 0) {
            throw new IllegalArgumentException("批次" + batch.batchNo + roleName + "停留时间不能为负数");
        }
        if (rule.minStayMin > rule.maxStayMin) {
            throw new IllegalArgumentException("批次" + batch.batchNo + roleName + " min_stay_min > max_stay_min");
        }
        if (rule.standardStayMin < rule.minStayMin || rule.standardStayMin > rule.maxStayMin) {
            throw new IllegalArgumentException("批次" + batch.batchNo + roleName + " standard_stay_min 必须位于 min/max 之间");
        }
        if ((rule.allowEarlyOut == null || rule.allowEarlyOut == 0) && rule.standardStayMin > rule.maxStayMin) {
            throw new IllegalArgumentException("批次" + batch.batchNo + roleName + " 不允许提前出柜但 standard_stay_min > max_stay_min");
        }
    }

    private void ensureCapacity(ProductionBatch batch, CabinetGroup group, Cabinet cabinet) {
        if (group.capacityKg == null || group.capacityKg.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("柜组" + group.groupCode + "容量未配置");
        }
        if (batch.quantityKg.compareTo(group.capacityKg) > 0) {
            if (group.allowSplit != null && group.allowSplit == 1) {
                throw new IllegalArgumentException("批次" + batch.batchNo + "数量" + batch.quantityKg
                        + "超过柜位" + cabinet.cabinetCode + "容量" + group.capacityKg
                        + "，数据库允许拆柜，但当前 schedule_task/cabinet_occupancy 缺少拆分份额字段，CP-SAT版本显式拒绝，不静默假装支持");
            }
            throw new IllegalArgumentException("批次" + batch.batchNo + "数量" + batch.quantityKg
                    + "超过柜位" + cabinet.cabinetCode + "容量" + group.capacityKg + "且 allow_split=false");
        }
    }

    private List<Cabinet> usableCabinets(CabinetGroup group, ScheduleConfig config) {
        List<Cabinet> cabinets = new ArrayList<>(config.cabinetsOf(group.id));
        cabinets.sort(Comparator.comparing((Cabinet c) -> c.seqNo == null ? 0 : c.seqNo)
                .thenComparing(c -> c.cabinetCode == null ? "" : c.cabinetCode)
                .thenComparing(c -> c.id == null ? Long.MAX_VALUE : c.id));
        if (cabinets.isEmpty()) {
            throw new IllegalArgumentException("柜组" + group.groupCode + "未配置启用柜位");
        }
        return cabinets;
    }

    private List<CabinetGroup> sortedGroups(List<CabinetGroup> groups) {
        List<CabinetGroup> result = new ArrayList<>(groups == null ? new ArrayList<>() : groups);
        result.sort(Comparator.comparing((CabinetGroup g) -> g.groupCode == null ? "" : g.groupCode)
                .thenComparing(g -> g.id == null ? Long.MAX_VALUE : g.id));
        return result;
    }

    private Map<Long, List<BatchAllowedRouteSegment>> loadCustomSegments(ProductionBatch batch, ScheduleConfig config) {
        Map<Long, List<BatchAllowedRouteSegment>> result = new LinkedHashMap<>();
        if (!"CUSTOM".equals(batch.routeMode)) {
            return result;
        }
        for (BatchAllowedRouteSegment segment : segmentMapper.selectList(batch.id, null)) {
            if (segment.lineId == null || !config.lineById.containsKey(segment.lineId)) {
                continue;
            }
            result.computeIfAbsent(segment.lineId, k -> new ArrayList<>()).add(segment);
        }
        for (List<BatchAllowedRouteSegment> list : result.values()) {
            list.sort(Comparator.comparing((BatchAllowedRouteSegment s) -> s.startRouteId == null ? Long.MIN_VALUE : s.startRouteId)
                    .thenComparing(s -> s.endRouteId == null ? Long.MAX_VALUE : s.endRouteId)
                    .thenComparing(s -> s.id == null ? Long.MAX_VALUE : s.id));
        }
        if (result.isEmpty()) {
            throw new IllegalArgumentException("CUSTOM 批次" + batch.batchNo + "必须配置 batch_allowed_route_segment，不能退回全部线路");
        }
        return result;
    }

    private void validateCustomSegments(ProductionBatch batch,
                                        Map<Long, List<BatchAllowedRouteSegment>> customSegments,
                                        List<RouteStepView> frontSteps,
                                        List<RouteStepView> middleSteps,
                                        List<RouteStepView> rearSteps,
                                        ScheduleConfig config) {
        if (!"CUSTOM".equals(batch.routeMode)) {
            return;
        }
        List<RouteStepView> all = new ArrayList<>();
        all.addAll(frontSteps);
        all.addAll(middleSteps);
        all.addAll(rearSteps);
        for (RouteStepView step : all) {
            if (!isRouteStepAllowed(step, customSegments, config)) {
                throw new IllegalArgumentException("CUSTOM片段不允许线路" + step.lineCode + "上的工序" + step.stepName + "(route_id=" + step.routeId + ")");
            }
        }
    }

    private boolean isRouteStepAllowed(RouteStepView step,
                                       Map<Long, List<BatchAllowedRouteSegment>> customSegments,
                                       ScheduleConfig config) {
        List<BatchAllowedRouteSegment> segments = customSegments.get(step.lineId);
        if (segments == null || segments.isEmpty()) {
            return false;
        }
        Integer stepSeq = routeSeq(config, step.lineId, step.routeId);
        if (stepSeq == null) {
            return false;
        }
        for (BatchAllowedRouteSegment segment : segments) {
            Integer startSeq = segment.startRouteId == null ? Integer.MIN_VALUE : routeSeq(config, step.lineId, segment.startRouteId);
            Integer endSeq = segment.endRouteId == null ? Integer.MAX_VALUE : routeSeq(config, step.lineId, segment.endRouteId);
            if (startSeq == null || endSeq == null) {
                continue;
            }
            if (stepSeq >= startSeq && stepSeq <= endSeq) {
                return true;
            }
        }
        return false;
    }

    private Integer routeSeq(ScheduleConfig config, Long lineId, Long routeId) {
        if (lineId == null || routeId == null) {
            return null;
        }
        for (List<RouteStepView> steps : config.routeStepsByLineCode.values()) {
            for (RouteStepView step : steps) {
                if (lineId.equals(step.lineId) && routeId.equals(step.routeId)) {
                    return step.seqNo;
                }
            }
        }
        return null;
    }

    private int estimateHorizon(ScheduleProblem problem) {
        int totalWorstCase = 0;
        int maxSingleRoute = 0;
        for (BatchJob job : problem.batchJobs) {
            int worstForBatch = 0;
            for (RoutePlan route : job.routePlans) {
                worstForBatch = Math.max(worstForBatch, route.totalMaxDuration());
            }
            totalWorstCase += worstForBatch;
            maxSingleRoute = Math.max(maxSingleRoute, worstForBatch);
        }
        int buffer = Math.max(1440, maxSingleRoute * 2);
        return Math.max(1440, totalWorstCase + buffer);
    }

    private LocalDateTime resolveDueTime(ProductionBatch batch) {
        // 当前 production_batch 表没有交期字段。后续如果添加 due_time，可在实体中增加字段后在这里返回。
        return null;
    }

    private int lineChange(Long a, Long b) {
        return a != null && b != null && !a.equals(b) ? 1 : 0;
    }

    private Comparator<RouteCandidate> candidateComparator() {
        return Comparator
                .comparing((RouteCandidate c) -> c.frontLineCode == null ? "" : c.frontLineCode)
                .thenComparing(c -> c.middleLineCode == null ? "" : c.middleLineCode)
                .thenComparing(c -> c.rearLineCode == null ? "" : c.rearLineCode)
                .thenComparing(c -> c.premixGroup == null || c.premixGroup.groupCode == null ? "" : c.premixGroup.groupCode)
                .thenComparing(c -> c.routeName == null ? "" : c.routeName);
    }

    private Comparator<RoutePlan> routePlanComparator() {
        return Comparator
                .comparing((RoutePlan r) -> r.frontLineCode == null ? "" : r.frontLineCode)
                .thenComparing(r -> r.middleLineCode == null ? "" : r.middleLineCode)
                .thenComparing(r -> r.rearLineCode == null ? "" : r.rearLineCode)
                .thenComparing(r -> firstCabinetCode(r, "PREMIX"))
                .thenComparing(r -> firstCabinetCode(r, "LEAF_STORAGE"))
                .thenComparing(r -> firstCabinetCode(r, "SILK_STORAGE"));
    }

    private String firstCabinetCode(RoutePlan route, String role) {
        for (RoutePlan.CabinetUse use : route.cabinetUses) {
            if (role.equals(use.cabinetRole)) {
                return use.cabinetCode == null ? "" : use.cabinetCode;
            }
        }
        return "";
    }
}
