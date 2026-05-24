package com.example.tobacco.schedule.ortools;

import com.example.tobacco.schedule.model.BatchJob;
import com.example.tobacco.schedule.model.OperationDef;
import com.example.tobacco.schedule.model.RoutePlan;
import com.example.tobacco.schedule.model.ScheduleProblem;
import com.google.ortools.sat.CpSolverStatus;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * CP-SAT 失败后的静态诊断器。
 *
 * <p>注意：OR-Tools CP-SAT 默认不会直接告诉业务层“是哪一条业务约束导致无解”。
 * 本类不再返回“常见原因”这种泛泛描述，而是根据已经构建好的 ScheduleProblem 和 ModelBuildResult，
 * 把可确定的硬冲突、最紧张的资源、候选路线分布、柜位/柜组/方向锁约束逐项展开，便于定位具体配置。</p>
 */
@Component
public class ScheduleFailureAnalyzer {
    private static final int MAX_DETAIL_ROWS = 12;

    public List<String> analyze(ScheduleProblem problem,
                                CpModelBuilder.ModelBuildResult build,
                                CpSolverStatus status) {
        List<String> diagnostics = new ArrayList<>();
        if (problem == null) {
            diagnostics.add("失败诊断：ScheduleProblem为空，无法分析具体业务原因");
            return diagnostics;
        }

        int routeCount = countRoutes(problem);
        int operationCount = countOperations(problem);
        int cabinetUseCount = countCabinetUses(problem);
        diagnostics.add("失败诊断：status=" + status.name()
                + "，batchCount=" + problem.batchJobs.size()
                + "，routePlanCount=" + routeCount
                + "，operationCount=" + operationCount
                + "，cabinetUseCount=" + cabinetUseCount
                + "，horizonMinutes=" + problem.horizonMinutes);

        if (status == CpSolverStatus.UNKNOWN) {
            diagnostics.add("求解器返回 UNKNOWN：60秒内未找到可行解或未完成证明；这通常是模型规模大或约束组合过紧。下面列出当前模型中可直接定位的紧约束。必要时可临时提高 maxTimeInSeconds 或减少批次数验证。");
        }

        analyzeRouteAvailability(problem, diagnostics);
        analyzeSingleBatchHorizon(problem, diagnostics);
        analyzeMandatoryNoOverlapLowerBounds(problem, diagnostics);
        analyzeTightOptionalResources(problem, diagnostics);
        analyzeDirectionLock(problem, diagnostics);
        analyzeCabinetGroupMutex(problem, diagnostics);

        if (!containsDefiniteReason(diagnostics)) {
            diagnostics.add("未发现“单批次最短路线超过horizon”或“所有批次必经的单资源最小负荷超过horizon”这类静态必然无解。更可能是多个批次在路线选择后，被 PROCESS/CABINET/CABINET_GROUP/DIRECTION_LOCK 的 NoOverlap 组合约束卡住；请优先查看上面列出的最紧资源和候选路线最少的批次。");
        }
        return diagnostics;
    }

    private void analyzeRouteAvailability(ScheduleProblem problem, List<String> diagnostics) {
        List<BatchRouteSummary> summaries = new ArrayList<>();
        for (BatchJob job : problem.batchJobs) {
            if (job.routePlans == null || job.routePlans.isEmpty()) {
                diagnostics.add("确定原因：批次" + batchName(job) + "没有任何候选路线，ExactlyOne(route)无法满足");
                continue;
            }
            RoutePlan shortest = shortestRoute(job);
            summaries.add(new BatchRouteSummary(job, shortest));
        }
        summaries.sort(Comparator
                .comparingInt((BatchRouteSummary s) -> s.job.routePlans.size())
                .thenComparingInt(s -> s.shortest == null ? Integer.MAX_VALUE : s.shortest.totalMinDuration())
                .thenComparing(s -> batchName(s.job)));

        int rows = Math.min(MAX_DETAIL_ROWS, summaries.size());
        for (int i = 0; i < rows; i++) {
            BatchRouteSummary s = summaries.get(i);
            diagnostics.add("候选路线诊断：批次" + batchName(s.job)
                    + " routePlanCount=" + s.job.routePlans.size()
                    + "，最短完整路线minDuration=" + (s.shortest == null ? "无" : s.shortest.totalMinDuration())
                    + "分钟，路线=" + routeName(s.shortest));
        }
    }

    private void analyzeSingleBatchHorizon(ScheduleProblem problem, List<String> diagnostics) {
        for (BatchJob job : problem.batchJobs) {
            if (job.routePlans == null || job.routePlans.isEmpty()) {
                continue;
            }
            RoutePlan shortest = shortestRoute(job);
            if (shortest != null && shortest.totalMinDuration() > problem.horizonMinutes) {
                diagnostics.add("确定原因：批次" + batchName(job)
                        + "最短完整路线也需要" + shortest.totalMinDuration()
                        + "分钟，超过horizonMinutes=" + problem.horizonMinutes
                        + "，路线=" + routeName(shortest));
            }
            for (RoutePlan route : job.routePlans) {
                for (OperationDef op : route.operations) {
                    if (op.minDurationForModel() > problem.horizonMinutes) {
                        diagnostics.add("确定原因：批次" + batchName(job)
                                + "的任务" + opName(op)
                                + "最小时长" + op.minDurationForModel()
                                + "分钟超过horizonMinutes=" + problem.horizonMinutes
                                + "，route=" + routeName(route));
                    }
                }
            }
        }
    }

    private void analyzeMandatoryNoOverlapLowerBounds(ScheduleProblem problem, List<String> diagnostics) {
        Map<String, ResourceLoad> mandatoryLoads = new LinkedHashMap<>();
        for (BatchJob job : problem.batchJobs) {
            if (job.routePlans == null || job.routePlans.isEmpty()) {
                continue;
            }
            Set<String> candidateKeys = intersectionResourceKeys(job);
            for (String key : candidateKeys) {
                int minNeed = Integer.MAX_VALUE;
                RoutePlan minRoute = null;
                for (RoutePlan route : job.routePlans) {
                    int duration = routeNoOverlapDurations(route).getOrDefault(key, 0);
                    if (duration < minNeed) {
                        minNeed = duration;
                        minRoute = route;
                    }
                }
                if (minNeed <= 0 || minNeed == Integer.MAX_VALUE) {
                    continue;
                }
                ResourceLoad load = mandatoryLoads.computeIfAbsent(key, ResourceLoad::new);
                load.totalMandatoryMinutes += minNeed;
                load.batchCount++;
                load.examples.add("批次" + batchName(job) + "至少" + minNeed + "分钟，route=" + routeName(minRoute));
            }
        }

        List<ResourceLoad> loads = new ArrayList<>(mandatoryLoads.values());
        loads.sort(Comparator
                .comparingInt((ResourceLoad r) -> r.totalMandatoryMinutes).reversed()
                .thenComparing(r -> r.key));

        int rows = 0;
        for (ResourceLoad load : loads) {
            if (load.totalMandatoryMinutes > problem.horizonMinutes) {
                diagnostics.add("确定原因：资源" + load.key
                        + "是" + load.batchCount + "个批次的必经NoOverlap资源，最小总占用"
                        + load.totalMandatoryMinutes + "分钟 > horizonMinutes=" + problem.horizonMinutes
                        + "。示例：" + firstExamples(load.examples));
            } else if (rows < MAX_DETAIL_ROWS && load.totalMandatoryMinutes >= Math.max(1, problem.horizonMinutes * 8 / 10)) {
                diagnostics.add("紧约束资源：" + load.key
                        + "是" + load.batchCount + "个批次的必经NoOverlap资源，最小总占用"
                        + load.totalMandatoryMinutes + "/" + problem.horizonMinutes
                        + "分钟。示例：" + firstExamples(load.examples));
                rows++;
            }
        }
    }

    private void analyzeTightOptionalResources(ScheduleProblem problem, List<String> diagnostics) {
        Map<String, ResourceCandidateLoad> optionalLoads = new HashMap<>();
        for (BatchJob job : problem.batchJobs) {
            if (job.routePlans == null || job.routePlans.isEmpty()) {
                continue;
            }
            Map<String, Integer> minByResourceForBatch = new HashMap<>();
            Map<String, Integer> routeHitCount = new HashMap<>();
            for (RoutePlan route : job.routePlans) {
                Map<String, Integer> routeDurations = routeNoOverlapDurations(route);
                for (Map.Entry<String, Integer> entry : routeDurations.entrySet()) {
                    if (entry.getValue() <= 0) {
                        continue;
                    }
                    routeHitCount.merge(entry.getKey(), 1, Integer::sum);
                    minByResourceForBatch.merge(entry.getKey(), entry.getValue(), Math::min);
                }
            }
            for (Map.Entry<String, Integer> entry : minByResourceForBatch.entrySet()) {
                ResourceCandidateLoad load = optionalLoads.computeIfAbsent(entry.getKey(), ResourceCandidateLoad::new);
                load.candidateBatchCount++;
                load.minPossibleMinutesAcrossCandidateBatches += entry.getValue();
                int hitCount = routeHitCount.getOrDefault(entry.getKey(), 0);
                load.examples.add("批次" + batchName(job) + "有" + hitCount + "/" + job.routePlans.size()
                        + "条候选路线会占用该资源，单批最小" + entry.getValue() + "分钟");
            }
        }

        List<ResourceCandidateLoad> loads = new ArrayList<>(optionalLoads.values());
        loads.sort(Comparator
                .comparingInt((ResourceCandidateLoad r) -> r.minPossibleMinutesAcrossCandidateBatches).reversed()
                .thenComparing(r -> r.key));
        int rows = Math.min(MAX_DETAIL_ROWS, loads.size());
        for (int i = 0; i < rows; i++) {
            ResourceCandidateLoad load = loads.get(i);
            diagnostics.add("资源压力诊断：" + load.key
                    + "，涉及批次数=" + load.candidateBatchCount
                    + "，这些批次若选择包含该资源的路线，单批最小占用合计="
                    + load.minPossibleMinutesAcrossCandidateBatches
                    + "分钟。示例：" + firstExamples(load.examples));
        }
    }

    private void analyzeDirectionLock(ScheduleProblem problem, List<String> diagnostics) {
        Map<String, DirectionLockSummary> byGroup = new LinkedHashMap<>();
        for (BatchJob job : problem.batchJobs) {
            if (job.routePlans == null) {
                continue;
            }
            for (RoutePlan route : job.routePlans) {
                for (RoutePlan.CabinetUse use : route.cabinetUses) {
                    if (!use.directionLockEnabled) {
                        continue;
                    }
                    DirectionLockSummary summary = byGroup.computeIfAbsent(use.cabinetGroupCode, DirectionLockSummary::new);
                    summary.routeCount++;
                    summary.batchNos.add(batchName(job));
                    String direction = use.outputLineCode == null ? String.valueOf(use.outputLineId) : use.outputLineCode;
                    summary.outputDirections.add(direction == null ? "null" : direction);
                    summary.examples.add("批次" + batchName(job) + " route=" + routeName(route)
                            + "，柜组=" + use.cabinetGroupCode
                            + "，出线=" + direction
                            + "，当前模型锁的是出柜任务NoOverlap");
                }
            }
        }
        List<DirectionLockSummary> rows = new ArrayList<>(byGroup.values());
        rows.sort(Comparator
                .comparingInt((DirectionLockSummary s) -> s.batchNos.size()).reversed()
                .thenComparing(s -> s.groupCode));
        for (int i = 0; i < Math.min(MAX_DETAIL_ROWS, rows.size()); i++) {
            DirectionLockSummary s = rows.get(i);
            diagnostics.add("方向锁诊断：柜组" + s.groupCode
                    + " directionLock候选路线数=" + s.routeCount
                    + "，涉及批次数=" + s.batchNos.size()
                    + "，候选出线=" + s.outputDirections
                    + "。示例：" + firstExamples(s.examples));
        }
    }

    private void analyzeCabinetGroupMutex(ScheduleProblem problem, List<String> diagnostics) {
        Map<String, GroupMutexSummary> byGroup = new LinkedHashMap<>();
        for (BatchJob job : problem.batchJobs) {
            if (job.routePlans == null) {
                continue;
            }
            for (RoutePlan route : job.routePlans) {
                for (RoutePlan.CabinetUse use : route.cabinetUses) {
                    if (use.groupAllowMultiBatch) {
                        continue;
                    }
                    GroupMutexSummary summary = byGroup.computeIfAbsent(use.cabinetGroupCode, GroupMutexSummary::new);
                    summary.routeCount++;
                    summary.batchNos.add(batchName(job));
                    summary.cabinetCodes.add(use.cabinetCode);
                    summary.examples.add("批次" + batchName(job) + " route=" + routeName(route)
                            + "，柜组=" + use.cabinetGroupCode
                            + "，柜位=" + use.cabinetCode
                            + "，allow_multi_batch_in_group=false，整组占用NoOverlap");
                }
            }
        }
        List<GroupMutexSummary> rows = new ArrayList<>(byGroup.values());
        rows.sort(Comparator
                .comparingInt((GroupMutexSummary s) -> s.batchNos.size()).reversed()
                .thenComparing(s -> s.groupCode));
        for (int i = 0; i < Math.min(MAX_DETAIL_ROWS, rows.size()); i++) {
            GroupMutexSummary s = rows.get(i);
            diagnostics.add("柜组互斥诊断：柜组" + s.groupCode
                    + " allow_multi_batch_in_group=false，候选路线数=" + s.routeCount
                    + "，涉及批次数=" + s.batchNos.size()
                    + "，涉及柜位=" + s.cabinetCodes
                    + "。示例：" + firstExamples(s.examples));
        }
    }

    private Set<String> intersectionResourceKeys(BatchJob job) {
        Set<String> intersection = null;
        for (RoutePlan route : job.routePlans) {
            Set<String> keys = new HashSet<>();
            for (Map.Entry<String, Integer> entry : routeNoOverlapDurations(route).entrySet()) {
                if (entry.getValue() > 0) {
                    keys.add(entry.getKey());
                }
            }
            if (intersection == null) {
                intersection = keys;
            } else {
                intersection.retainAll(keys);
            }
        }
        return intersection == null ? new HashSet<>() : intersection;
    }

    private Map<String, Integer> routeNoOverlapDurations(RoutePlan route) {
        Map<String, Integer> result = new LinkedHashMap<>();
        if (route == null) {
            return result;
        }
        for (OperationDef op : route.operations) {
            if (op.useResourceNoOverlap && op.resourceKey != null && op.minDurationForModel() > 0) {
                result.merge(op.resourceKey, op.minDurationForModel(), Integer::sum);
            }
        }
        for (RoutePlan.CabinetUse use : route.cabinetUses) {
            int span = opMin(use.inOperation) + opMin(use.stayOperation) + opMin(use.outOrFeedOperation) + opMin(use.clearOperation);
            if (span > 0) {
                result.merge("CABINET:" + use.cabinetCode, span, Integer::sum);
                if (!use.groupAllowMultiBatch) {
                    result.merge("CABINET_GROUP:" + use.cabinetGroupCode, span, Integer::sum);
                }
            }
            if (use.directionLockEnabled && opMin(use.outOrFeedOperation) > 0) {
                result.merge("DIRECTION_LOCK:" + use.cabinetGroupCode, opMin(use.outOrFeedOperation), Integer::sum);
            }
        }
        return result;
    }

    private int opMin(OperationDef op) {
        return op == null ? 0 : op.minDurationForModel();
    }

    private RoutePlan shortestRoute(BatchJob job) {
        if (job.routePlans == null || job.routePlans.isEmpty()) {
            return null;
        }
        return job.routePlans.stream()
                .min(Comparator.comparingInt(RoutePlan::totalMinDuration)
                        .thenComparing(r -> r.routeName == null ? "" : r.routeName))
                .orElse(null);
    }

    private int countRoutes(ScheduleProblem problem) {
        int total = 0;
        for (BatchJob job : problem.batchJobs) {
            total += job.routePlans == null ? 0 : job.routePlans.size();
        }
        return total;
    }

    private int countOperations(ScheduleProblem problem) {
        int total = 0;
        for (BatchJob job : problem.batchJobs) {
            if (job.routePlans == null) {
                continue;
            }
            for (RoutePlan route : job.routePlans) {
                total += route.operations == null ? 0 : route.operations.size();
            }
        }
        return total;
    }

    private int countCabinetUses(ScheduleProblem problem) {
        int total = 0;
        for (BatchJob job : problem.batchJobs) {
            if (job.routePlans == null) {
                continue;
            }
            for (RoutePlan route : job.routePlans) {
                total += route.cabinetUses == null ? 0 : route.cabinetUses.size();
            }
        }
        return total;
    }

    private String batchName(BatchJob job) {
        if (job == null) {
            return "null";
        }
        return (job.batchNo == null || job.batchNo.isBlank()) ? String.valueOf(job.batchId) : job.batchNo;
    }

    private String routeName(RoutePlan route) {
        if (route == null) {
            return "无";
        }
        String name = route.routeName == null ? "未命名路线" : route.routeName;
        return "#" + route.routeIndex + " " + name;
    }

    private String opName(OperationDef op) {
        if (op == null) {
            return "null";
        }
        return op.taskType + "/" + op.taskName + "(" + op.resourceKey + ")";
    }

    private String firstExamples(List<String> examples) {
        if (examples == null || examples.isEmpty()) {
            return "无";
        }
        int rows = Math.min(3, examples.size());
        return String.join(" | ", examples.subList(0, rows));
    }

    private boolean containsDefiniteReason(List<String> diagnostics) {
        for (String item : diagnostics) {
            if (item != null && item.startsWith("确定原因：")) {
                return true;
            }
        }
        return false;
    }

    private static class BatchRouteSummary {
        private final BatchJob job;
        private final RoutePlan shortest;

        private BatchRouteSummary(BatchJob job, RoutePlan shortest) {
            this.job = job;
            this.shortest = shortest;
        }
    }

    private static class ResourceLoad {
        private final String key;
        private int totalMandatoryMinutes;
        private int batchCount;
        private final List<String> examples = new ArrayList<>();

        private ResourceLoad(String key) {
            this.key = key;
        }
    }

    private static class ResourceCandidateLoad {
        private final String key;
        private int candidateBatchCount;
        private int minPossibleMinutesAcrossCandidateBatches;
        private final List<String> examples = new ArrayList<>();

        private ResourceCandidateLoad(String key) {
            this.key = key;
        }
    }

    private static class DirectionLockSummary {
        private final String groupCode;
        private int routeCount;
        private final Set<String> batchNos = new HashSet<>();
        private final Set<String> outputDirections = new HashSet<>();
        private final List<String> examples = new ArrayList<>();

        private DirectionLockSummary(String groupCode) {
            this.groupCode = groupCode;
        }
    }

    private static class GroupMutexSummary {
        private final String groupCode;
        private int routeCount;
        private final Set<String> batchNos = new HashSet<>();
        private final Set<String> cabinetCodes = new HashSet<>();
        private final List<String> examples = new ArrayList<>();

        private GroupMutexSummary(String groupCode) {
            this.groupCode = groupCode;
        }
    }
}
