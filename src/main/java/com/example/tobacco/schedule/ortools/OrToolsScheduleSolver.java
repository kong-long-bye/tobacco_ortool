package com.example.tobacco.schedule.ortools;

import com.example.tobacco.schedule.model.BatchJob;
import com.example.tobacco.schedule.model.OperationDef;
import com.example.tobacco.schedule.model.RoutePlan;
import com.example.tobacco.schedule.model.ScheduleProblem;
import com.example.tobacco.schedule.model.ScheduleSolution;
import com.google.ortools.Loader;
import com.google.ortools.sat.CpSolver;
import com.google.ortools.sat.CpSolverStatus;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * OR-Tools CP-SAT 全局排产求解器。
 */
@Service
public class OrToolsScheduleSolver {
    private final CpModelBuilder modelBuilder;
    private final ScheduleObjectiveBuilder objectiveBuilder;
    private final CpSolutionDecoder solutionDecoder;

    public OrToolsScheduleSolver(CpModelBuilder modelBuilder,
                                 ScheduleObjectiveBuilder objectiveBuilder,
                                 CpSolutionDecoder solutionDecoder) {
        Loader.loadNativeLibraries();
        this.modelBuilder = modelBuilder;
        this.objectiveBuilder = objectiveBuilder;
        this.solutionDecoder = solutionDecoder;
    }

    public ScheduleSolution solve(ScheduleProblem problem) {
        long started = System.currentTimeMillis();
        CpModelBuilder.ModelBuildResult build = modelBuilder.build(problem);
        objectiveBuilder.minimize(build);

        String validation = build.model.validate();
        if (validation != null && !validation.isBlank()) {
            List<String> reasons = new ArrayList<>(problem.diagnostics);
            reasons.add("CP-SAT模型校验失败：" + validation);
            return ScheduleSolution.fail("MODEL_INVALID", reasons, System.currentTimeMillis() - started);
        }

        CpSolver solver = new CpSolver();
        // 单线程 + 固定随机种子保证同一批次集合的输出稳定，不受输入 batchIds 顺序影响。
        solver.getParameters().setNumSearchWorkers(7);
        solver.getParameters().setRandomSeed(20260521);
        solver.getParameters().setMaxTimeInSeconds(60.0);
        solver.getParameters().setLogSearchProgress(true);

        CpSolverStatus status = solver.solve(build.model);
        long elapsed = System.currentTimeMillis() - started;
        if (status == CpSolverStatus.OPTIMAL || status == CpSolverStatus.FEASIBLE) {
            return solutionDecoder.decode(build, solver, status.name(), elapsed);
        }

        List<String> reasons = new ArrayList<>(problem.diagnostics);
        reasons.add("求解器状态：" + status.name());
        reasons.addAll(diagnoseFailure(problem));
        return ScheduleSolution.fail(status.name(), reasons, elapsed);
    }

    /**
     * CP-SAT 本身在普通求解失败时不会返回业务语义的“唯一原因”。
     * 这里补充可复现的确定性诊断：候选路线数量、单批时长下界、强制资源下界。
     */
    private List<String> diagnoseFailure(ScheduleProblem problem) {
        List<String> reasons = new ArrayList<>();
        reasons.add("诊断摘要：batchCount=" + problem.batchJobs.size() + ", horizonMinutes=" + problem.horizonMinutes);
        addRouteDiagnostics(problem, reasons);
        addHorizonDiagnostics(problem, reasons);
        addForcedResourceDiagnostics(problem, reasons);
        reasons.add("说明：以上为失败后的具体诊断项。若没有出现“确定不可行”，则通常是多个可选路线、柜位NoOverlap、柜组互斥、方向锁约束组合后冲突；需要结合列出的候选路线数和最高负载资源继续定位。");
        return reasons;
    }

    private void addRouteDiagnostics(ScheduleProblem problem, List<String> reasons) {
        for (BatchJob job : problem.batchJobs) {
            if (job.routePlans.isEmpty()) {
                reasons.add("确定不可行：批次" + job.batchNo + "没有任何候选路线");
                continue;
            }
            int minDuration = job.routePlans.stream().mapToInt(RoutePlan::totalMinDuration).min().orElse(0);
            int maxDuration = job.routePlans.stream().mapToInt(RoutePlan::totalMaxDuration).max().orElse(0);
            reasons.add("批次" + job.batchNo + "：候选路线数=" + job.routePlans.size()
                    + ", 单批最短理论时长=" + minDuration + "min, 单批最长理论时长=" + maxDuration + "min");
        }
    }

    private void addHorizonDiagnostics(ScheduleProblem problem, List<String> reasons) {
        for (BatchJob job : problem.batchJobs) {
            int minDuration = job.routePlans.stream().mapToInt(RoutePlan::totalMinDuration).min().orElse(0);
            if (minDuration > problem.horizonMinutes) {
                reasons.add("确定不可行：批次" + job.batchNo + "最短理论时长" + minDuration
                        + "min 已超过 horizonMinutes=" + problem.horizonMinutes);
            }
        }
    }

    private void addForcedResourceDiagnostics(ScheduleProblem problem, List<String> reasons) {
        Map<String, Integer> forcedLoads = new LinkedHashMap<>();
        for (BatchJob job : problem.batchJobs) {
            Map<String, Integer> commonLoads = null;
            for (RoutePlan route : job.routePlans) {
                Map<String, Integer> routeLoads = routeResourceLoads(route);
                if (commonLoads == null) {
                    commonLoads = new LinkedHashMap<>(routeLoads);
                } else {
                    commonLoads.entrySet().removeIf(entry -> !routeLoads.containsKey(entry.getKey()));
                    for (Map.Entry<String, Integer> entry : commonLoads.entrySet()) {
                        entry.setValue(Math.min(entry.getValue(), routeLoads.get(entry.getKey())));
                    }
                }
            }
            if (commonLoads != null) {
                for (Map.Entry<String, Integer> entry : commonLoads.entrySet()) {
                    forcedLoads.merge(entry.getKey(), entry.getValue(), Integer::sum);
                }
            }
        }

        List<Map.Entry<String, Integer>> sorted = forcedLoads.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder()))
                .toList();

        boolean hasOverload = false;
        for (Map.Entry<String, Integer> entry : sorted) {
            if (entry.getValue() > problem.horizonMinutes) {
                hasOverload = true;
                reasons.add("确定不可行：强制资源[" + entry.getKey() + "]理论最小占用" + entry.getValue()
                        + "min 超过 horizonMinutes=" + problem.horizonMinutes);
            }
        }
        if (!hasOverload) {
            int limit = Math.min(10, sorted.size());
            for (int i = 0; i < limit; i++) {
                Map.Entry<String, Integer> entry = sorted.get(i);
                reasons.add("强制资源负载Top" + (i + 1) + "：[" + entry.getKey() + "] >= "
                        + entry.getValue() + "min / horizon " + problem.horizonMinutes + "min");
            }
        }
    }

    private Map<String, Integer> routeResourceLoads(RoutePlan route) {
        Map<String, Integer> loads = new LinkedHashMap<>();
        for (OperationDef op : route.operations) {
            if (op.useResourceNoOverlap && op.resourceKey != null) {
                loads.merge("任务资源 " + op.resourceKey, op.minDurationForModel(), Integer::sum);
            }
        }
        for (RoutePlan.CabinetUse use : route.cabinetUses) {
            int occupancyDuration = use.inOperation.minDurationForModel()
                    + use.stayOperation.minDurationForModel()
                    + use.outOrFeedOperation.minDurationForModel();
            if (use.clearOperation != null && use.clearOperation != use.outOrFeedOperation) {
                occupancyDuration += use.clearOperation.minDurationForModel();
            }
            loads.merge("柜位 " + use.cabinetCode, occupancyDuration, Integer::sum);
            if (!use.groupAllowMultiBatch) {
                loads.merge("柜组互斥 " + use.cabinetGroupCode, occupancyDuration, Integer::sum);
            }
            if (use.directionLockEnabled) {
                loads.merge("方向锁 " + use.cabinetGroupCode, use.outOrFeedOperation.minDurationForModel(), Integer::sum);
            }
        }
        return loads;
    }
}
