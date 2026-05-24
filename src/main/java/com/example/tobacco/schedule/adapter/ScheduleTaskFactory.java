package com.example.tobacco.schedule.adapter;

import com.example.tobacco.entity.CabinetOccupancy;
import com.example.tobacco.entity.ScheduleTask;
import com.example.tobacco.schedule.model.ScheduleSolution;
import com.example.tobacco.schedule.model.ScheduledOperation;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 将 ScheduleSolution 转换为落库实体 schedule_task 和 cabinet_occupancy。
 */
@Component
public class ScheduleTaskFactory {

    public List<ScheduleTask> buildTasks(Long planId, ScheduleSolution solution) {
        List<ScheduleTask> result = new ArrayList<>();
        for (ScheduledOperation op : solution.operations) {
            ScheduleTask task = new ScheduleTask();
            task.planId = planId;
            task.batchId = op.batchId;
            task.lineId = op.lineId;
            task.lineCode = op.lineCode;
            task.routeId = op.routeId;
            task.cabinetId = op.cabinetId;
            task.cabinetCode = op.cabinetCode;
            task.taskType = op.taskType;
            task.taskName = op.taskName;
            task.resourceKey = op.resourceKey;
            task.quantityKg = op.quantityKg;
            task.startTime = toTime(solution.planStartTime, op.startMinute);
            task.endTime = toTime(solution.planStartTime, op.endMinute);
            task.durationMin = op.durationMin;
            task.seqNo = op.seqNo;
            task.taskStatus = "PLANNED";
            result.add(task);
        }
        return result;
    }

    public List<CabinetOccupancy> buildOccupancies(Long planId, ScheduleSolution solution) {
        List<CabinetOccupancy> result = new ArrayList<>();
        for (ScheduleSolution.CabinetOccupancySlot slot : solution.cabinetOccupancies) {
            CabinetOccupancy occupancy = new CabinetOccupancy();
            occupancy.planId = planId;
            occupancy.batchId = slot.batchId;
            occupancy.cabinetId = slot.cabinetId;
            occupancy.cabinetGroupId = slot.cabinetGroupId;
            occupancy.cabinetTypeId = slot.cabinetTypeId;
            occupancy.inStartTime = toTime(solution.planStartTime, slot.inStartMinute);
            occupancy.inFinishTime = toTime(solution.planStartTime, slot.inFinishMinute);
            occupancy.minOutTime = toTime(solution.planStartTime, slot.minOutMinute);
            occupancy.standardOutTime = toTime(solution.planStartTime, slot.standardOutMinute);
            occupancy.maxOutTime = toTime(solution.planStartTime, slot.maxOutMinute);
            occupancy.outStartTime = toTime(solution.planStartTime, slot.outStartMinute);
            occupancy.outFinishTime = toTime(solution.planStartTime, slot.outFinishMinute);
            occupancy.releaseTime = toTime(solution.planStartTime, slot.releaseMinute);
            occupancy.status = "RELEASED";
            result.add(occupancy);
        }
        return result;
    }

    private LocalDateTime toTime(LocalDateTime base, int minute) {
        return base.plusMinutes(minute);
    }
}
