package com.example.tobacco.schedule.validator;

import com.example.tobacco.schedule.model.BatchJob;
import com.example.tobacco.schedule.model.ScheduleProblem;
import com.example.tobacco.schedule.model.ScheduleSolution;
import com.example.tobacco.schedule.model.ScheduledOperation;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 求解后、落库前的业务不变量校验。
 */
@Component
public class ScheduleSolutionValidator {

    public void validate(ScheduleProblem problem, ScheduleSolution solution) {
        if (solution == null || !solution.success) {
            throw new IllegalArgumentException("排班解为空或求解失败");
        }
        validateOneRoutePerBatch(problem, solution);
        validateOperationOrder(solution);
        validateResourceNoOverlap(solution.operations);
        validateCabinetOccupancy(solution.cabinetOccupancies);
        validateStayWindows(solution.cabinetOccupancies);
        validateDirectionLock(solution.cabinetOccupancies);
    }

    private void validateOneRoutePerBatch(ScheduleProblem problem, ScheduleSolution solution) {
        Set<Long> expected = new HashSet<>();
        for (BatchJob job : problem.batchJobs) {
            expected.add(job.batchId);
        }
        Set<Long> actual = new HashSet<>();
        for (ScheduledOperation op : solution.operations) {
            actual.add(op.batchId);
        }
        if (!expected.equals(actual)) {
            throw new IllegalStateException("求解结果批次集合不一致，expected=" + expected + ", actual=" + actual);
        }
    }

    private void validateOperationOrder(ScheduleSolution solution) {
        Map<Long, List<ScheduledOperation>> byBatch = new HashMap<>();
        for (ScheduledOperation op : solution.operations) {
            byBatch.computeIfAbsent(op.batchId, key -> new ArrayList<>()).add(op);
        }
        for (Map.Entry<Long, List<ScheduledOperation>> entry : byBatch.entrySet()) {
            List<ScheduledOperation> ops = entry.getValue();
            ops.sort(Comparator.comparingInt(op -> op.opIndex));
            Integer routeIndex = null;
            int previousEnd = 0;
            for (ScheduledOperation op : ops) {
                if (routeIndex == null) {
                    routeIndex = op.routeIndex;
                } else if (!routeIndex.equals(op.routeIndex)) {
                    throw new IllegalStateException("批次" + entry.getKey() + "选择了多条路线");
                }
                if (op.startMinute < previousEnd) {
                    throw new IllegalStateException("批次" + entry.getKey() + "工序顺序重叠：" + op.taskName);
                }
                previousEnd = op.endMinute;
            }
        }
    }

    private void validateResourceNoOverlap(List<ScheduledOperation> operations) {
        Map<String, List<ScheduledOperation>> byResource = new HashMap<>();
        for (ScheduledOperation op : operations) {
            if (op.resourceKey != null && (op.resourceKey.startsWith("PROCESS:") || op.resourceKey.startsWith("FEEDER:"))) {
                byResource.computeIfAbsent(op.resourceKey, key -> new ArrayList<>()).add(op);
            }
        }
        for (Map.Entry<String, List<ScheduledOperation>> entry : byResource.entrySet()) {
            List<ScheduledOperation> ops = entry.getValue();
            ops.sort(Comparator.comparingInt(op -> op.startMinute));
            for (int i = 1; i < ops.size(); i++) {
                if (ops.get(i).startMinute < ops.get(i - 1).endMinute) {
                    throw new IllegalStateException("资源" + entry.getKey() + "存在任务重叠");
                }
            }
        }
    }

    private void validateCabinetOccupancy(List<ScheduleSolution.CabinetOccupancySlot> slots) {
        Map<String, List<ScheduleSolution.CabinetOccupancySlot>> byCabinet = new HashMap<>();
        Map<String, List<ScheduleSolution.CabinetOccupancySlot>> byGroupWhenExclusive = new HashMap<>();
        for (ScheduleSolution.CabinetOccupancySlot slot : slots) {
            byCabinet.computeIfAbsent(slot.cabinetCode, key -> new ArrayList<>()).add(slot);
            if (!slot.groupAllowMultiBatch) {
                byGroupWhenExclusive.computeIfAbsent(slot.cabinetGroupCode, key -> new ArrayList<>()).add(slot);
            }
        }
        assertNoOverlap(byCabinet, "柜位");
        assertNoOverlap(byGroupWhenExclusive, "独占柜组");
    }

    private void validateStayWindows(List<ScheduleSolution.CabinetOccupancySlot> slots) {
        for (ScheduleSolution.CabinetOccupancySlot slot : slots) {
            if (slot.outStartMinute < slot.minOutMinute) {
                throw new IllegalStateException("柜位" + slot.cabinetCode + "出柜早于 min_stay_min");
            }
            if (!slot.allowEarlyOut && slot.outStartMinute < slot.standardOutMinute) {
                throw new IllegalStateException("柜位" + slot.cabinetCode + " allow_early_out=false 但早于 standard_stay_min 出柜");
            }
            if (slot.outStartMinute > slot.maxOutMinute) {
                throw new IllegalStateException("柜位" + slot.cabinetCode + "出柜晚于 max_stay_min");
            }
        }
    }

    private void validateDirectionLock(List<ScheduleSolution.CabinetOccupancySlot> slots) {
        Map<String, List<ScheduleSolution.CabinetOccupancySlot>> byGroup = new HashMap<>();
        for (ScheduleSolution.CabinetOccupancySlot slot : slots) {
            if (slot.directionLockEnabled) {
                byGroup.computeIfAbsent(slot.cabinetGroupCode, key -> new ArrayList<>()).add(slot);
            }
        }
        for (Map.Entry<String, List<ScheduleSolution.CabinetOccupancySlot>> entry : byGroup.entrySet()) {
            List<ScheduleSolution.CabinetOccupancySlot> values = entry.getValue();
            values.sort(Comparator.comparingInt(s -> s.outStartMinute));
            for (int i = 1; i < values.size(); i++) {
                if (values.get(i).outStartMinute < values.get(i - 1).outFinishMinute) {
                    throw new IllegalStateException("方向锁柜组" + entry.getKey() + "出柜任务重叠");
                }
            }
        }
    }

    private void assertNoOverlap(Map<String, List<ScheduleSolution.CabinetOccupancySlot>> grouped, String label) {
        for (Map.Entry<String, List<ScheduleSolution.CabinetOccupancySlot>> entry : grouped.entrySet()) {
            List<ScheduleSolution.CabinetOccupancySlot> slots = entry.getValue();
            slots.sort(Comparator.comparingInt(s -> s.inStartMinute));
            for (int i = 1; i < slots.size(); i++) {
                if (slots.get(i).inStartMinute < slots.get(i - 1).releaseMinute) {
                    throw new IllegalStateException(label + entry.getKey() + "存在占用重叠");
                }
            }
        }
    }
}
