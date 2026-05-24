package com.example.tobacco.schedule;

import com.example.tobacco.entity.BatchCabinetRule;
import com.example.tobacco.entity.CabinetGroup;
import com.example.tobacco.entity.CabinetType;
import com.example.tobacco.entity.ProductionBatch;
import com.example.tobacco.entity.ScheduleTask;
import com.example.tobacco.entity.CabinetOccupancy;
import com.example.tobacco.schedule.model.CabinetUsagePlan;
import com.example.tobacco.schedule.model.RouteCandidate;
import com.example.tobacco.schedule.model.RouteGraph;
import com.example.tobacco.schedule.model.RouteStepView;
import com.example.tobacco.schedule.model.ScheduleConfig;
import com.example.tobacco.schedule.model.SolveResult;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 贪心排班求解器，对单条候选路线进行完整试排。
 */
@Service
public class GreedyScheduleSolver {
    private final RouteTaskBuilder routeTaskBuilder;
    private final TaskDurationCalculator durationCalculator;
    private final CabinetAllocator cabinetAllocator;
    private final CabinetRuleChecker cabinetRuleChecker;

    /**
     * 构造函数。
     */
    public GreedyScheduleSolver(RouteTaskBuilder routeTaskBuilder,
                                TaskDurationCalculator durationCalculator,
                                CabinetAllocator cabinetAllocator,
                                CabinetRuleChecker cabinetRuleChecker) {
        this.routeTaskBuilder = routeTaskBuilder;
        this.durationCalculator = durationCalculator;
        this.cabinetAllocator = cabinetAllocator;
        this.cabinetRuleChecker = cabinetRuleChecker;
    }

    /**
     * 对一条候选路线进行试排。传入的 timeline 和 lockManager 是副本，失败不会污染正式排班。
     *
     * @param batch 批次
     * @param candidate 候选路线
     * @param config 排班配置
     * @param graph 路线图
     * @param rules 批次柜位规则
     * @param planStartTime 计划开始时间
     * @param timeline 资源时间轴副本
     * @param lockManager 方向锁副本
     * @return 试排结果
     */
    public SolveResult trySolve(ProductionBatch batch,
                                RouteCandidate candidate,
                                ScheduleConfig config,
                                RouteGraph graph,
                                Map<Long, BatchCabinetRule> rules,
                                LocalDateTime planStartTime,
                                ResourceTimeline timeline,
                                CabinetGroupLockManager lockManager) {
        try {
            SolveResult result = new SolveResult();
            result.success = true;
            result.timeline = timeline;
            result.lockManager = lockManager;
            LocalDateTime current = planStartTime;
            int seq = 1;

            // 前段：A/B 普通工序，直到预混柜。
            current = scheduleProcessSteps(batch, routeTaskBuilder.buildFrontSteps(graph, candidate), current, timeline, result.tasks, seq);
            seq = result.tasks.size() + 1;

            // 预混柜：固定出线或允许出线完全来自数据库 fixed_output_line_id / cabinet_group_exit_line。
            List<CabinetGroup> premixGroups = new ArrayList<>();
            premixGroups.add(candidate.premixGroup);
            CabinetUsagePlan premix = scheduleCabinet(batch, premixGroups, candidate.premixTypeCode,
                    candidate.frontLineId, candidate.middleLineId, current, config, rules, timeline, lockManager,
                    false, false, result, seq, "预混柜", candidate.middleLineId);
            current = premix.releaseEnd;
            seq = result.tasks.size() + 1;

            // 中段：预混柜后到储叶柜前。
            current = scheduleProcessSteps(batch, routeTaskBuilder.buildMiddleSteps(graph, candidate), current, timeline, result.tasks, seq);
            seq = result.tasks.size() + 1;

            // 储叶柜：候选柜组来自数据库，方向锁是否启用也由数据库配置决定。
            CabinetUsagePlan leaf = scheduleCabinet(batch, candidate.leafStorageGroups, candidate.leafStorageTypeCode,
                    candidate.middleLineId, candidate.rearLineId, current, config, rules, timeline, lockManager,
                    true, false, result, seq, "储叶柜", candidate.rearLineId);
            candidate.leafStorageGroup = leaf.group;
            current = leaf.releaseEnd;
            seq = result.tasks.size() + 1;

            // 后段：储叶柜后到贮丝柜前。
            current = scheduleProcessSteps(batch, routeTaskBuilder.buildRearSteps(graph, candidate), current, timeline, result.tasks, seq);
            seq = result.tasks.size() + 1;

            // 贮丝柜：候选柜组/柜位来自数据库，供丝资源绑定具体柜位。
            CabinetUsagePlan silk = scheduleCabinet(batch, candidate.silkStorageGroups, candidate.silkStorageTypeCode,
                    candidate.rearLineId, null, current, config, rules, timeline, lockManager,
                    false, true, result, seq, "贮丝柜", candidate.rearLineId);
            candidate.silkStorageGroup = silk.group;
            current = silk.releaseEnd;

            result.endTime = current;
            result.message = candidate.routeName;
            return result;
        } catch (Exception e) {
            return SolveResult.fail(candidate.routeName + " 试排失败：" + e.getMessage());
        }
    }

    /**
     * 排一组普通工序任务。
     */
    private LocalDateTime scheduleProcessSteps(ProductionBatch batch,
                                               List<RouteStepView> steps,
                                               LocalDateTime current,
                                               ResourceTimeline timeline,
                                               List<ScheduleTask> tasks,
                                               int startSeq) {
        int seq = startSeq;
        for (RouteStepView step : steps) {
            int duration = durationCalculator.processDuration(batch.quantityKg, step.capacityKgPerHour);
            String resourceKey = "PROCESS:" + step.lineCode + ":" + step.stepName;
            LocalDateTime start = timeline.findEarliestAvailable(resourceKey, current, duration);
            LocalDateTime end = start.plusMinutes(duration);
            timeline.add(resourceKey, start, end);
            ScheduleTask task = new ScheduleTask();
            task.batchId = batch.id;
            task.lineId = step.lineId;
            task.routeId = step.routeId;
            task.taskType = "PROCESS";
            task.taskName = step.lineCode + "线" + step.stepName;
            task.resourceKey = resourceKey;
            task.quantityKg = batch.quantityKg;
            task.startTime = start;
            task.endTime = end;
            task.durationMin = duration;
            task.seqNo = seq++;
            task.taskStatus = "PLANNED";
            tasks.add(task);
            current = end;
        }
        return current;
    }

    /**
     * 排柜位任务，并生成柜位占用记录。
     */
    private CabinetUsagePlan scheduleCabinet(ProductionBatch batch,
                                             List<CabinetGroup> groups,
                                             String cabinetTypeCode,
                                             Long inputLineId,
                                             Long outputLineId,
                                             LocalDateTime current,
                                             ScheduleConfig config,
                                             Map<Long, BatchCabinetRule> rules,
                                             ResourceTimeline timeline,
                                             CabinetGroupLockManager lockManager,
                                             boolean useDirectionLock,
                                             boolean silkMode,
                                             SolveResult result,
                                             int startSeq,
                                             String cabinetTypeName,
                                             Long taskLineId) {
        if (cabinetTypeCode == null) {
            throw new IllegalArgumentException(cabinetTypeName + "未找到数据库柜位类型配置");
        }
        CabinetType type = config.cabinetTypeByCode.get(cabinetTypeCode);
        if (type == null) {
            throw new IllegalArgumentException(cabinetTypeName + "类型" + cabinetTypeCode + "未加载");
        }
        BatchCabinetRule rule = cabinetRuleChecker.resolveRule(rules, type.id);
        CabinetUsagePlan plan;
        if (silkMode) {
            plan = cabinetAllocator.allocateSilkCabinet(batch, groups, rule, inputLineId, current, config, timeline);
        } else {
            plan = cabinetAllocator.allocateNormalCabinet(batch, groups, rule, inputLineId, outputLineId, current,
                    config, timeline, lockManager, useDirectionLock);
        }

        CabinetGroup group = plan.group;
        int seq = startSeq;
        String cabinetKey = cabinetAllocator.cabinetResourceKey(plan.cabinet);
        result.tasks.add(buildTask(batch, taskLineId, plan.cabinet.id, "IN_CABINET",
                "入" + cabinetTypeName + group.groupCode + "-" + plan.cabinet.cabinetCode,
                cabinetKey, plan.inStart, plan.inEnd, plan.inDurationMin, seq++));
        result.tasks.add(buildTask(batch, taskLineId, plan.cabinet.id, "STAY_CABINET",
                cabinetTypeName + "停留" + group.groupCode + "-" + plan.cabinet.cabinetCode,
                cabinetKey, plan.inEnd, plan.outStart, plan.stayDurationMin, seq++));
        if (silkMode) {
            result.tasks.add(buildTask(batch, taskLineId, plan.cabinet.id, "FEED",
                    "喂丝机供丝" + group.groupCode + "-" + plan.cabinet.cabinetCode,
                    plan.feederResourceKey, plan.outStart, plan.outEnd, plan.outDurationMin, seq++));
        } else {
            result.tasks.add(buildTask(batch, taskLineId, plan.cabinet.id, "OUT_CABINET",
                    "出" + cabinetTypeName + group.groupCode + "-" + plan.cabinet.cabinetCode,
                    cabinetKey, plan.outStart, plan.outEnd, plan.outDurationMin, seq++));
        }
        if (plan.clearDurationMin > 0) {
            result.tasks.add(buildTask(batch, taskLineId, plan.cabinet.id, "CLEAR_CABINET",
                    "清柜" + group.groupCode + "-" + plan.cabinet.cabinetCode,
                    cabinetKey, plan.outEnd, plan.releaseEnd, plan.clearDurationMin, seq++));
        }

        CabinetOccupancy occupancy = new CabinetOccupancy();
        occupancy.batchId = batch.id;
        occupancy.cabinetId = plan.cabinet.id;
        occupancy.cabinetTypeId = group.cabinetTypeId;
        occupancy.quantityKg = batch.quantityKg;
        occupancy.inStartTime = plan.inStart;
        occupancy.inFinishTime = plan.inEnd;
        occupancy.minOutTime = plan.minOutStart;
        occupancy.standardOutTime = plan.standardOutStart;
        occupancy.maxOutTime = plan.maxOutStart;
        occupancy.outStartTime = plan.outStart;
        // 保存柜位释放时间；need_cleaning=0 时 releaseEnd 等于 outEnd。
        occupancy.outFinishTime = plan.releaseEnd;
        occupancy.status = "RELEASED";
        result.occupancies.add(occupancy);
        return plan;
    }

    /**
     * 构造排班任务实体。
     */
    private ScheduleTask buildTask(ProductionBatch batch,
                                   Long lineId,
                                   Long cabinetId,
                                   String taskType,
                                   String taskName,
                                   String resourceKey,
                                   LocalDateTime start,
                                   LocalDateTime end,
                                   int durationMin,
                                   int seqNo) {
        ScheduleTask task = new ScheduleTask();
        task.batchId = batch.id;
        task.lineId = lineId;
        task.cabinetId = cabinetId;
        task.taskType = taskType;
        task.taskName = taskName;
        task.resourceKey = resourceKey;
        task.quantityKg = batch.quantityKg;
        task.startTime = start;
        task.endTime = end;
        task.durationMin = durationMin <= 0 ? (int) Duration.between(start, end).toMinutes() : durationMin;
        task.seqNo = seqNo;
        task.taskStatus = "PLANNED";
        return task;
    }
}
