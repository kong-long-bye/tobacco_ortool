package com.example.tobacco.schedule.ortools;

import com.example.tobacco.schedule.model.BatchJob;
import com.example.tobacco.schedule.model.OperationDef;
import com.example.tobacco.schedule.model.RoutePlan;
import com.example.tobacco.schedule.model.ScheduleSolution;
import com.example.tobacco.schedule.model.ScheduledOperation;
import com.google.ortools.sat.CpSolver;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 将 CpSolver 变量值解码成业务 ScheduleSolution。
 */
@Component
public class CpSolutionDecoder {

    public ScheduleSolution decode(CpModelBuilder.ModelBuildResult build,
                                   CpSolver solver,
                                   String solverStatus,
                                   long solveTimeMillis) {
        ScheduleSolution solution = new ScheduleSolution();
        solution.success = true;
        solution.solverStatus = solverStatus;
        solution.objectiveValue = solver.objectiveValue();
        solution.solveTimeMillis = solveTimeMillis;
        solution.planStartTime = build.problem.planStartTime;
        solution.makespanMinutes = Math.toIntExact(solver.value(build.makespan));
        solution.planEndTime = solution.planStartTime.plusMinutes(solution.makespanMinutes);

        Map<Long, Integer> batchFirstStart = new LinkedHashMap<>();
        for (BatchJob job : build.problem.batchJobs) {
            RoutePlan selectedRoute = null;
            for (RoutePlan route : job.routePlans) {
                if (solver.booleanValue(build.routeSelected.get(route))) {
                    selectedRoute = route;
                    break;
                }
            }
            if (selectedRoute == null) {
                throw new IllegalStateException("求解器返回解中批次" + job.batchNo + "没有选中路线");
            }
            int firstStart = Integer.MAX_VALUE;
            for (OperationDef def : selectedRoute.operations) {
                CpModelBuilder.OperationVar var = build.operationVars.get(def);
                ScheduledOperation op = decodeOperation(solver, def, var);
                firstStart = Math.min(firstStart, op.startMinute);
                solution.operations.add(op);
            }
            for (RoutePlan.CabinetUse use : selectedRoute.cabinetUses) {
                solution.cabinetOccupancies.add(decodeCabinetUse(solver, build, job, use));
            }
            batchFirstStart.put(job.batchId, firstStart);
        }

        solution.operations.sort(Comparator.comparingInt((ScheduledOperation op) -> op.startMinute)
                .thenComparingInt(op -> op.endMinute)
                .thenComparing(op -> op.batchId)
                .thenComparingInt(op -> op.opIndex));
        for (int i = 0; i < solution.operations.size(); i++) {
            solution.operations.get(i).seqNo = i + 1;
        }
        solution.cabinetOccupancies.sort(Comparator.comparingInt((ScheduleSolution.CabinetOccupancySlot s) -> s.inStartMinute)
                .thenComparing(s -> s.cabinetCode == null ? "" : s.cabinetCode)
                .thenComparing(s -> s.batchId));
        solution.finalBatchOrder.addAll(batchFirstStart.entrySet().stream()
                .sorted(Map.Entry.<Long, Integer>comparingByValue().thenComparing(Map.Entry.comparingByKey()))
                .map(Map.Entry::getKey)
                .toList());
        return solution;
    }

    private ScheduledOperation decodeOperation(CpSolver solver,
                                               OperationDef def,
                                               CpModelBuilder.OperationVar var) {
        ScheduledOperation op = new ScheduledOperation();
        op.batchId = def.batchId;
        op.batchNo = def.batchNo;
        op.routeIndex = def.routeIndex;
        op.opIndex = def.opIndex;
        op.taskType = def.taskType;
        op.taskName = def.taskName;
        op.resourceKey = def.resourceKey;
        op.lineId = def.lineId;
        op.lineCode = def.lineCode;
        op.routeId = def.routeId;
        op.cabinetId = def.cabinetId;
        op.cabinetCode = def.cabinetCode;
        op.cabinetGroupId = def.cabinetGroupId;
        op.cabinetGroupCode = def.cabinetGroupCode;
        op.cabinetTypeId = def.cabinetTypeId;
        op.cabinetRole = def.cabinetRole;
        op.occupancyKey = def.occupancyKey;
        op.quantityKg = def.quantityKg;
        op.startMinute = Math.toIntExact(solver.value(var.start));
        op.endMinute = Math.toIntExact(solver.value(var.end));
        op.durationMin = Math.toIntExact(solver.value(var.duration));
        return op;
    }

    private ScheduleSolution.CabinetOccupancySlot decodeCabinetUse(CpSolver solver,
                                                                   CpModelBuilder.ModelBuildResult build,
                                                                   BatchJob job,
                                                                   RoutePlan.CabinetUse use) {
        CpModelBuilder.OperationVar in = build.operationVars.get(use.inOperation);
        CpModelBuilder.OperationVar outOrFeed = build.operationVars.get(use.outOrFeedOperation);
        CpModelBuilder.OperationVar clear = build.operationVars.get(use.clearOperation);
        int inStart = Math.toIntExact(solver.value(in.start));
        int inFinish = Math.toIntExact(solver.value(in.end));
        int outStart = Math.toIntExact(solver.value(outOrFeed.start));
        int outFinish = Math.toIntExact(solver.value(outOrFeed.end));
        int release = Math.toIntExact(solver.value(clear.end));

        ScheduleSolution.CabinetOccupancySlot slot = new ScheduleSolution.CabinetOccupancySlot();
        slot.batchId = job.batchId;
        slot.batchNo = job.batchNo;
        slot.occupancyKey = use.occupancyKey;
        slot.cabinetRole = use.cabinetRole;
        slot.cabinetTypeId = use.cabinetTypeId;
        slot.cabinetGroupId = use.cabinetGroupId;
        slot.cabinetGroupCode = use.cabinetGroupCode;
        slot.cabinetId = use.cabinetId;
        slot.cabinetCode = use.cabinetCode;
        slot.inStartMinute = inStart;
        slot.inFinishMinute = inFinish;
        slot.minOutMinute = inFinish + use.minStayMin;
        slot.standardOutMinute = inFinish + use.standardStayMin;
        slot.maxOutMinute = inFinish + use.maxStayMin;
        slot.outStartMinute = outStart;
        slot.outFinishMinute = outFinish;
        slot.releaseMinute = release;
        slot.allowEarlyOut = use.allowEarlyOut;
        slot.directionLockEnabled = use.directionLockEnabled;
        slot.groupAllowMultiBatch = use.groupAllowMultiBatch;
        return slot;
    }
}
