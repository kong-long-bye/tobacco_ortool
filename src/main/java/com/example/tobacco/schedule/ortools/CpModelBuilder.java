package com.example.tobacco.schedule.ortools;

import com.example.tobacco.schedule.model.BatchJob;
import com.example.tobacco.schedule.model.OperationDef;
import com.example.tobacco.schedule.model.RoutePlan;
import com.example.tobacco.schedule.model.ScheduleProblem;
import com.google.ortools.sat.BoolVar;
import com.google.ortools.sat.CpModel;
import com.google.ortools.sat.IntVar;
import com.google.ortools.sat.IntervalVar;
import com.google.ortools.sat.LinearArgument;
import com.google.ortools.sat.LinearExpr;
import com.google.ortools.sat.Literal;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 构建 CP-SAT 模型：路线选择、可选任务、资源 NoOverlap、柜位停留和目标中间变量。
 */
@Component
public class CpModelBuilder {

    public ModelBuildResult build(ScheduleProblem problem) {
        CpModel model = new CpModel();
        ModelBuildResult result = new ModelBuildResult();
        result.model = model;
        result.problem = problem;

        int horizon = problem.horizonMinutes;
        Map<String, List<IntervalVar>> resourceIntervals = new LinkedHashMap<>();
        Map<String, List<IntervalVar>> cabinetOccupancyIntervals = new LinkedHashMap<>();
        Map<String, List<IntervalVar>> cabinetGroupIntervals = new LinkedHashMap<>();
        Map<String, List<IntervalVar>> directionLockIntervals = new LinkedHashMap<>();

        for (BatchJob job : problem.batchJobs) {
            List<Literal> routeLiterals = new ArrayList<>();
            for (RoutePlan route : job.routePlans) {
                BoolVar selected = model.newBoolVar("select_b" + job.batchId + "_r" + route.routeIndex);
                result.routeSelected.put(route, selected);
                routeLiterals.add(selected);
                buildOperations(model, result, route, selected, horizon, resourceIntervals);
                buildRouteSequence(model, result, route, selected);
                buildCabinetUseIntervals(model, result, route, selected, horizon,
                        cabinetOccupancyIntervals, cabinetGroupIntervals, directionLockIntervals);
                buildWaitingVariables(model, result, route, selected, horizon);
            }
            model.addExactlyOne(routeLiterals);

            IntVar completion = model.newIntVar(0, horizon, "completion_b" + job.batchId);
            result.batchCompletionVars.put(job.batchId, completion);
            for (RoutePlan route : job.routePlans) {
                BoolVar selected = result.routeSelected.get(route);
                OperationDef last = route.operations.get(route.operations.size() - 1);
                OperationVar lastVar = result.operationVars.get(last);
                model.addEquality(completion, lastVar.end).onlyEnforceIf(selected);
            }
        }

        addNoOverlap(model, resourceIntervals);
        addNoOverlap(model, cabinetOccupancyIntervals);
        addNoOverlap(model, cabinetGroupIntervals);
        addNoOverlap(model, directionLockIntervals);
        buildAggregateVariables(model, result, horizon);
        return result;
    }

    private void buildOperations(CpModel model,
                                 ModelBuildResult result,
                                 RoutePlan route,
                                 BoolVar selected,
                                 int horizon,
                                 Map<String, List<IntervalVar>> resourceIntervals) {
        for (OperationDef op : route.operations) {
            int maxDuration = op.maxDurationForModel();
            IntVar start = model.newIntVar(0, horizon, "s_" + op.opKey);
            IntVar end = model.newIntVar(0, horizon, "e_" + op.opKey);
            IntVar duration = model.newIntVar(0, maxDuration, "d_" + op.opKey);

            if (op.variableDuration) {
                model.addGreaterOrEqual(duration, op.minDurationForModel()).onlyEnforceIf(selected);
                model.addLessOrEqual(duration, op.maxDurationForModel()).onlyEnforceIf(selected);
            } else {
                model.addEquality(duration, op.maxDurationForModel()).onlyEnforceIf(selected);
            }
            model.addEquality(duration, 0).onlyEnforceIf(selected.not());
            model.addEquality(start, 0).onlyEnforceIf(selected.not());
            model.addEquality(end, 0).onlyEnforceIf(selected.not());

            IntervalVar interval = model.newOptionalIntervalVar(start, duration, end, selected, "iv_" + op.opKey);
            OperationVar opVar = new OperationVar();
            opVar.def = op;
            opVar.start = start;
            opVar.end = end;
            opVar.duration = duration;
            opVar.interval = interval;
            opVar.presence = selected;
            result.operationVars.put(op, opVar);

            if (op.useResourceNoOverlap && op.resourceKey != null) {
                resourceIntervals.computeIfAbsent(op.resourceKey, key -> new ArrayList<>()).add(interval);
            }

            if (op.variableDuration) {
                IntVar deviation = model.newIntVar(0, horizon, "stay_dev_" + op.opKey);
                // 用线性约束表达 abs(duration - standard)，避免 AddAbsEquality 的 enforcement 支持差异。
                model.addGreaterOrEqual(deviation, LinearExpr.affine(duration, 1, -op.standardDuration)).onlyEnforceIf(selected);
                model.addGreaterOrEqual(deviation, LinearExpr.affine(duration, -1, op.standardDuration)).onlyEnforceIf(selected);
                model.addEquality(deviation, 0).onlyEnforceIf(selected.not());
                result.standardStayDeviationVars.add(deviation);
            }
        }
    }

    private void buildRouteSequence(CpModel model, ModelBuildResult result, RoutePlan route, BoolVar selected) {
        for (int i = 1; i < route.operations.size(); i++) {
            OperationVar previous = result.operationVars.get(route.operations.get(i - 1));
            OperationVar next = result.operationVars.get(route.operations.get(i));
            model.addGreaterOrEqual(next.start, previous.end).onlyEnforceIf(selected);
        }
    }

    private void buildCabinetUseIntervals(CpModel model,
                                          ModelBuildResult result,
                                          RoutePlan route,
                                          BoolVar selected,
                                          int horizon,
                                          Map<String, List<IntervalVar>> cabinetOccupancyIntervals,
                                          Map<String, List<IntervalVar>> cabinetGroupIntervals,
                                          Map<String, List<IntervalVar>> directionLockIntervals) {
        for (RoutePlan.CabinetUse use : route.cabinetUses) {
            OperationVar in = result.operationVars.get(use.inOperation);
            OperationVar outOrFeed = result.operationVars.get(use.outOrFeedOperation);
            OperationVar clear = result.operationVars.get(use.clearOperation);

            IntVar span = model.newIntVar(0, horizon, "occ_span_" + safe(use.occupancyKey));
            model.addEquality(span, difference(clear.end, in.start)).onlyEnforceIf(selected);
            model.addEquality(span, 0).onlyEnforceIf(selected.not());
            IntervalVar occupancyInterval = model.newOptionalIntervalVar(in.start, span, clear.end, selected,
                    "occ_" + safe(use.occupancyKey));
            cabinetOccupancyIntervals.computeIfAbsent("CABINET:" + use.cabinetCode, key -> new ArrayList<>()).add(occupancyInterval);
            if (!use.groupAllowMultiBatch) {
                cabinetGroupIntervals.computeIfAbsent("CABINET_GROUP:" + use.cabinetGroupCode, key -> new ArrayList<>()).add(occupancyInterval);
            }
            if (use.directionLockEnabled) {
                // 第一版保守建模：方向锁柜组的出柜任务互斥，避免同一锁窗口内交叉切换方向。
                directionLockIntervals.computeIfAbsent("DIRECTION_LOCK:" + use.cabinetGroupCode, key -> new ArrayList<>()).add(outOrFeed.interval);
            }

            CabinetUseVar useVar = new CabinetUseVar();
            useVar.use = use;
            useVar.occupancyInterval = occupancyInterval;
            useVar.span = span;
            result.cabinetUseVars.put(use, useVar);
        }
    }

    private void buildWaitingVariables(CpModel model,
                                       ModelBuildResult result,
                                       RoutePlan route,
                                       BoolVar selected,
                                       int horizon) {
        for (int i = 1; i < route.operations.size(); i++) {
            OperationVar previous = result.operationVars.get(route.operations.get(i - 1));
            OperationVar next = result.operationVars.get(route.operations.get(i));
            IntVar gap = model.newIntVar(0, horizon, "wait_b" + route.operations.get(i).batchId
                    + "_r" + route.routeIndex + "_" + i);
            model.addEquality(gap, difference(next.start, previous.end)).onlyEnforceIf(selected);
            model.addEquality(gap, 0).onlyEnforceIf(selected.not());
            result.waitingVars.add(gap);
        }
    }

    private void buildAggregateVariables(CpModel model, ModelBuildResult result, int horizon) {
        List<IntVar> completionVars = new ArrayList<>(result.batchCompletionVars.values());
        result.makespan = model.newIntVar(0, horizon, "makespan");
        model.addMaxEquality(result.makespan, completionVars);

        result.totalCompletion = model.newIntVar(0, (long) horizon * Math.max(1, completionVars.size()), "total_completion");
        model.addEquality(result.totalCompletion, LinearExpr.sum(completionVars.toArray(new LinearArgument[0])));

        result.totalWaiting = model.newIntVar(0, (long) horizon * Math.max(1, result.waitingVars.size()), "total_waiting");
        if (result.waitingVars.isEmpty()) {
            model.addEquality(result.totalWaiting, 0);
        } else {
            model.addEquality(result.totalWaiting, LinearExpr.sum(result.waitingVars.toArray(new LinearArgument[0])));
        }

        result.standardStayDeviation = model.newIntVar(0, (long) horizon * Math.max(1, result.standardStayDeviationVars.size()),
                "standard_stay_deviation");
        if (result.standardStayDeviationVars.isEmpty()) {
            model.addEquality(result.standardStayDeviation, 0);
        } else {
            model.addEquality(result.standardStayDeviation,
                    LinearExpr.sum(result.standardStayDeviationVars.toArray(new LinearArgument[0])));
        }
    }

    private void addNoOverlap(CpModel model, Map<String, List<IntervalVar>> byResource) {
        for (List<IntervalVar> intervals : byResource.values()) {
            if (intervals.size() > 1) {
                model.addNoOverlap(intervals);
            }
        }
    }

    private LinearExpr difference(IntVar left, IntVar right) {
        return LinearExpr.weightedSum(new LinearArgument[]{left, right}, new long[]{1, -1});
    }

    private String safe(String value) {
        return value == null ? "NULL" : value.replace(':', '_').replace('.', '_').replace('-', '_');
    }

    public static class ModelBuildResult {
        public CpModel model;
        public ScheduleProblem problem;
        public Map<RoutePlan, BoolVar> routeSelected = new IdentityHashMap<>();
        public Map<OperationDef, OperationVar> operationVars = new IdentityHashMap<>();
        public Map<RoutePlan.CabinetUse, CabinetUseVar> cabinetUseVars = new IdentityHashMap<>();
        public Map<Long, IntVar> batchCompletionVars = new LinkedHashMap<>();
        public List<IntVar> waitingVars = new ArrayList<>();
        public List<IntVar> standardStayDeviationVars = new ArrayList<>();
        public IntVar makespan;
        public IntVar totalCompletion;
        public IntVar totalWaiting;
        public IntVar standardStayDeviation;
    }

    public static class OperationVar {
        public OperationDef def;
        public IntVar start;
        public IntVar end;
        public IntVar duration;
        public IntervalVar interval;
        public BoolVar presence;
    }

    public static class CabinetUseVar {
        public RoutePlan.CabinetUse use;
        public IntervalVar occupancyInterval;
        public IntVar span;
    }
}
