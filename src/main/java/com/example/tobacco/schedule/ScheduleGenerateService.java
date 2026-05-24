package com.example.tobacco.schedule;

import com.example.tobacco.dto.CandidateRouteExportResponse;
import com.example.tobacco.dto.ScheduleGenerateRequest;
import com.example.tobacco.dto.ScheduleGenerateResponse;
import com.example.tobacco.entity.CabinetOccupancy;
import com.example.tobacco.entity.ProductionBatch;
import com.example.tobacco.entity.SchedulePlan;
import com.example.tobacco.entity.ScheduleTask;
import com.example.tobacco.mapper.CabinetOccupancyMapper;
import com.example.tobacco.mapper.ScheduleConfigMapper;
import com.example.tobacco.mapper.SchedulePlanMapper;
import com.example.tobacco.mapper.ScheduleTaskMapper;
import com.example.tobacco.schedule.adapter.ScheduleProblemFactory;
import com.example.tobacco.schedule.adapter.ScheduleTaskFactory;
import com.example.tobacco.schedule.model.BatchJob;
import com.example.tobacco.schedule.model.OperationDef;
import com.example.tobacco.schedule.model.RouteGraph;
import com.example.tobacco.schedule.model.RoutePlan;
import com.example.tobacco.schedule.model.RouteRejectReason;
import com.example.tobacco.schedule.model.ScheduleConfig;
import com.example.tobacco.schedule.model.ScheduleProblem;
import com.example.tobacco.schedule.model.ScheduleSolution;
import com.example.tobacco.schedule.model.ScheduledOperation;
import com.example.tobacco.schedule.ortools.OrToolsScheduleSolver;
import com.example.tobacco.schedule.validator.ScheduleSolutionValidator;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 排班计划生成主服务。新版本只负责编排事务、锁批次、构建问题、调用 OR-Tools、落库。
 */
@Service
public class ScheduleGenerateService {
    private final SchedulePlanMapper schedulePlanMapper;
    private final ScheduleTaskMapper scheduleTaskMapper;
    private final CabinetOccupancyMapper cabinetOccupancyMapper;
    private final ScheduleConfigMapper scheduleConfigMapper;
    private final ScheduleConfigLoader configLoader;
    private final RouteGraphBuilder routeGraphBuilder;
    private final ScheduleProblemFactory problemFactory;
    private final OrToolsScheduleSolver solver;
    private final ScheduleTaskFactory taskFactory;
    private final ScheduleSolutionValidator solutionValidator;

    public ScheduleGenerateService(SchedulePlanMapper schedulePlanMapper,
                                   ScheduleTaskMapper scheduleTaskMapper,
                                   CabinetOccupancyMapper cabinetOccupancyMapper,
                                   ScheduleConfigMapper scheduleConfigMapper,
                                   ScheduleConfigLoader configLoader,
                                   RouteGraphBuilder routeGraphBuilder,
                                   ScheduleProblemFactory problemFactory,
                                   OrToolsScheduleSolver solver,
                                   ScheduleTaskFactory taskFactory,
                                   ScheduleSolutionValidator solutionValidator) {
        this.schedulePlanMapper = schedulePlanMapper;
        this.scheduleTaskMapper = scheduleTaskMapper;
        this.cabinetOccupancyMapper = cabinetOccupancyMapper;
        this.scheduleConfigMapper = scheduleConfigMapper;
        this.configLoader = configLoader;
        this.routeGraphBuilder = routeGraphBuilder;
        this.problemFactory = problemFactory;
        this.solver = solver;
        this.taskFactory = taskFactory;
        this.solutionValidator = solutionValidator;
    }

    /**
     * 生成排班计划。batchIds 只表示参与排班的集合，不表示排班顺序。
     */
    @Transactional(rollbackFor = Exception.class)
    public ScheduleGenerateResponse generate(ScheduleGenerateRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("请求不能为空");
        }
        LocalDateTime planStartTime = request.planStartTime == null ? LocalDateTime.now() : request.planStartTime;
        String planName = (request.planName == null || request.planName.trim().isEmpty())
                ? "OR-Tools全局优化排班计划" : request.planName.trim();

        List<ProductionBatch> batches = loadAndLockBatches(request.batchIds);
        if (batches.isEmpty()) {
            throw new IllegalArgumentException("没有可排班的批次");
        }
        assertAllNew(batches);
        List<Long> batchIds = batches.stream().map(b -> b.id).sorted().toList();
        scheduleConfigMapper.updateBatchStatusByIds(batchIds, "SCHEDULING");

        SchedulePlan plan = new SchedulePlan();
        plan.planName = planName;
        plan.planStartTime = planStartTime;
        plan.status = "SCHEDULING";
        plan.remark = "OR-Tools CP-SAT 全局优化排班生成中";
        schedulePlanMapper.insert(plan);

        ScheduleConfig config = configLoader.load();
        RouteGraph graph = routeGraphBuilder.build(config);
        ScheduleProblem problem = problemFactory.build(planName, planStartTime, batches, config, graph);
        ScheduleSolution solution = solver.solve(problem);
        if (!solution.success) {
            throw new IllegalArgumentException("OR-Tools未找到可行解。" + String.join("；", solution.diagnostics));
        }
        solutionValidator.validate(problem, solution);

        List<ScheduleTask> tasks = taskFactory.buildTasks(plan.id, solution);
        List<CabinetOccupancy> occupancies = taskFactory.buildOccupancies(plan.id, solution);
        // 补齐处理量。柜位占用按批次取 quantityKg。
        Map<Long, ProductionBatch> batchById = new HashMap<>();
        for (ProductionBatch batch : batches) {
            batchById.put(batch.id, batch);
        }
        for (CabinetOccupancy occupancy : occupancies) {
            ProductionBatch batch = batchById.get(occupancy.batchId);
            occupancy.quantityKg = batch == null ? null : batch.quantityKg;
        }

        if (!tasks.isEmpty()) {
            scheduleTaskMapper.batchInsert(tasks);
        }
        if (!occupancies.isEmpty()) {
            cabinetOccupancyMapper.batchInsert(occupancies);
        }
        scheduleConfigMapper.updateBatchStatusByIds(batchIds, "SCHEDULED");

        plan.status = "GENERATED";
        plan.planEndTime = solution.planEndTime;
        plan.objectiveValue = BigDecimal.valueOf(solution.objectiveValue);
        plan.solverStatus = solution.solverStatus;
        plan.solveTimeMillis = solution.solveTimeMillis;
        plan.remark = "OR-Tools CP-SAT 全局优化排班生成，batchIds为集合语义";
        schedulePlanMapper.updateGeneratedResult(plan);

        ScheduleGenerateResponse response = new ScheduleGenerateResponse();
        response.planId = plan.id;
        response.planName = plan.planName;
        response.taskCount = tasks.size();
        response.startTime = planStartTime;
        response.endTime = solution.planEndTime;
        response.objectiveValue = solution.objectiveValue;
        response.solverStatus = solution.solverStatus;
        response.solveTimeMillis = solution.solveTimeMillis;
        response.finalBatchOrder.addAll(solution.finalBatchOrder);
        return response;
    }

    /**
     * 导出当前批次的候选线路。
     *
     * <p>该方法只构建候选线路，不调用 OR-Tools，不创建 schedule_plan，
     * 不写 schedule_task/cabinet_occupancy，也不修改批次状态。用于排查
     * “某个柜位是否进入候选线路”、“候选线路为什么被过滤”。</p>
     */
    public CandidateRouteExportResponse exportCandidateRoutes(ScheduleGenerateRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("请求不能为空");
        }
        LocalDateTime planStartTime = request.planStartTime == null ? LocalDateTime.now() : request.planStartTime;
        String planName = (request.planName == null || request.planName.trim().isEmpty())
                ? "候选线路调试导出" : request.planName.trim();

        List<ProductionBatch> batches = loadBatchesForPreview(request.batchIds);
        if (batches.isEmpty()) {
            throw new IllegalArgumentException("没有可查看候选线路的批次");
        }

        ScheduleConfig config = configLoader.load();
        RouteGraph graph = routeGraphBuilder.build(config);
        ScheduleProblem problem = problemFactory.buildCandidatePreview(planName, planStartTime, batches, config, graph);

        CandidateRouteExportResponse response = buildCandidateRouteExportResponse(problem);
        Path file = writeCandidateRoutesCsv(problem, response);
        response.fileName = file.getFileName().toString();
        response.filePath = file.toAbsolutePath().toString();
        response.downloadUrl = "/api/schedule-plans/candidate-routes/files/" + response.fileName;
        response.diagnostics.add("候选线路导出完成：只生成CSV调试文件，未执行OR-Tools，未落库，未修改批次状态");
        response.diagnostics.add("查看 1129.2 是否进入候选：在CSV中筛选 premixCabinet/leafCabinet/silkCabinet 包含 1129.2 的行");
        response.diagnostics.add("如果某柜位没有出现在 ACCEPTED_ROUTE 行，请查看同批次的 REJECTED_REASON 行，里面有具体过滤阶段和原因");
        return response;
    }


    /**
     * 导出 OR-Tools 求解后的线路选择明细。
     *
     * <p>该接口会构建候选线路并运行 OR-Tools，但不创建 schedule_plan，
     * 不写 schedule_task/cabinet_occupancy，也不修改批次状态。用于排查
     * “候选线路存在，但求解器为什么最终选了另一个柜位/为什么等待”。</p>
     */
    public CandidateRouteExportResponse exportSolveDebug(ScheduleGenerateRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("请求不能为空");
        }
        LocalDateTime planStartTime = request.planStartTime == null ? LocalDateTime.now() : request.planStartTime;
        String planName = (request.planName == null || request.planName.trim().isEmpty())
                ? "求解线路选择调试导出" : request.planName.trim();

        List<ProductionBatch> batches = loadBatchesForPreview(request.batchIds);
        if (batches.isEmpty()) {
            throw new IllegalArgumentException("没有可查看求解调试的批次");
        }

        ScheduleConfig config = configLoader.load();
        RouteGraph graph = routeGraphBuilder.build(config);
        ScheduleProblem problem = problemFactory.buildCandidatePreview(planName, planStartTime, batches, config, graph);
        ScheduleSolution solution = solver.solve(problem);

        CandidateRouteExportResponse response = buildCandidateRouteExportResponse(problem);
        Path file = writeSolveDebugCsv(problem, solution, response);
        response.fileName = file.getFileName().toString();
        response.filePath = file.toAbsolutePath().toString();
        response.downloadUrl = "/api/schedule-plans/solve-debug/files/" + response.fileName;
        response.diagnostics.add("求解调试导出完成：已运行OR-Tools，但未落库、未修改批次状态");
        response.diagnostics.add("solverStatus=" + solution.solverStatus + ", success=" + solution.success
                + ", objectiveValue=" + solution.objectiveValue + ", makespanMinutes=" + solution.makespanMinutes);
        response.diagnostics.add("CSV中 SELECTED_ROUTE/SELECTED_OPERATION/CABINET_OCCUPANCY 是最终解；UNSELECTED_ROUTE 是有候选但未被求解器选择的线路");
        response.diagnostics.add("如果1129.2在UNSELECTED_ROUTE而1129.1在SELECTED_ROUTE，说明不是候选缺失，而是约束/目标函数选择导致");
        return response;
    }

    public Resource loadCandidateRouteExportFile(String fileName) {
        if (fileName == null || fileName.isBlank()
                || fileName.contains("/") || fileName.contains("\\") || fileName.contains("..")) {
            throw new IllegalArgumentException("非法文件名：" + fileName);
        }
        Path dir = candidateRouteExportDir();
        Path file = dir.resolve(fileName).normalize();
        if (!file.startsWith(dir) || !Files.exists(file) || !Files.isRegularFile(file)) {
            throw new IllegalArgumentException("候选线路导出文件不存在：" + fileName);
        }
        return new FileSystemResource(file);
    }


    public Resource loadSolveDebugExportFile(String fileName) {
        if (fileName == null || fileName.isBlank()
                || fileName.contains("/") || fileName.contains("\\") || fileName.contains("..")) {
            throw new IllegalArgumentException("非法文件名：" + fileName);
        }
        Path dir = solveDebugExportDir();
        Path file = dir.resolve(fileName).normalize();
        if (!file.startsWith(dir) || !Files.exists(file) || !Files.isRegularFile(file)) {
            throw new IllegalArgumentException("求解调试导出文件不存在：" + fileName);
        }
        return new FileSystemResource(file);
    }

    public List<SchedulePlan> listPlans() {
        return schedulePlanMapper.selectList();
    }

    /**
     * 删除排班计划及其任务、柜位占用记录，并恢复对应批次状态。
     *
     * <p>删除接口必须保持事务性：任意一步失败时，计划、任务、柜位占用和批次状态都不能出现半删除状态。
     * 这里先锁定 schedule_plan 行，避免同一个计划被并发删除或在删除过程中被其他事务读取到不一致状态。
     * 批次 ID 同时从 schedule_task 和 cabinet_occupancy 收集，防止历史脏数据导致只删任务却漏恢复批次。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public void deletePlan(Long planId) {
        if (planId == null) {
            throw new IllegalArgumentException("planId不能为空");
        }
        SchedulePlan plan = schedulePlanMapper.selectByIdForUpdate(planId);
        if (plan == null) {
            throw new IllegalArgumentException("排班计划不存在：" + planId);
        }

        Set<Long> batchIds = new HashSet<>();
        batchIds.addAll(scheduleTaskMapper.selectBatchIdsByPlanId(planId));
        batchIds.addAll(cabinetOccupancyMapper.selectBatchIdsByPlanId(planId));

        cabinetOccupancyMapper.deleteByPlanId(planId);
        scheduleTaskMapper.deleteByPlanId(planId);
        schedulePlanMapper.deleteById(planId);

        if (!batchIds.isEmpty()) {
            List<Long> sortedBatchIds = new ArrayList<>(batchIds);
            sortedBatchIds.sort(Comparator.naturalOrder());
            scheduleConfigMapper.updateBatchStatusByIds(sortedBatchIds, "NEW");
        }
    }

    public List<ScheduleTask> listTasks(Long planId) {
        if (planId == null) {
            throw new IllegalArgumentException("planId不能为空");
        }
        return scheduleTaskMapper.selectByPlanId(planId);
    }

    private CandidateRouteExportResponse buildCandidateRouteExportResponse(ScheduleProblem problem) {
        CandidateRouteExportResponse response = new CandidateRouteExportResponse();
        response.batchCount = problem.batchJobs.size();
        for (BatchJob job : problem.batchJobs) {
            int routeCount = job.routePlans == null ? 0 : job.routePlans.size();
            int rejectCount = job.rejectReasons == null ? 0 : job.rejectReasons.size();
            response.routePlanCount += routeCount;
            response.rejectReasonCount += rejectCount;

            CandidateRouteExportResponse.BatchCandidateSummary summary = new CandidateRouteExportResponse.BatchCandidateSummary();
            summary.batchId = job.batchId;
            summary.batchNo = job.batchNo;
            summary.routeMode = job.batch == null ? null : job.batch.routeMode;
            summary.rawCandidateCount = job.rawCandidateCount;
            summary.routePlanCount = routeCount;
            summary.rejectReasonCount = rejectCount;

            if (job.routePlans != null) {
                for (int i = 0; i < Math.min(5, job.routePlans.size()); i++) {
                    RoutePlan route = job.routePlans.get(i);
                    summary.sampleRoutes.add("#" + route.routeIndex + " " + route.routeName);
                }
            }
            if (job.rejectReasons != null) {
                for (int i = 0; i < Math.min(5, job.rejectReasons.size()); i++) {
                    summary.sampleRejectReasons.add(job.rejectReasons.get(i).toString());
                }
            }
            response.batchSummaries.add(summary);
        }
        return response;
    }

    private Path writeCandidateRoutesCsv(ScheduleProblem problem, CandidateRouteExportResponse response) {
        try {
            Path dir = candidateRouteExportDir();
            Files.createDirectories(dir);
            String timestamp = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").format(LocalDateTime.now());
            String fileName = "candidate-routes-" + timestamp + "-" + UUID.randomUUID().toString().substring(0, 8) + ".csv";
            Path file = dir.resolve(fileName);

            StringBuilder csv = new StringBuilder();
            // UTF-8 BOM，方便 Excel 直接识别中文。
            csv.append('﻿');
            appendCsvRow(csv, List.of(
                    "recordType", "batchId", "batchNo", "routeMode", "quantityKg",
                    "rawCandidateCount", "routePlanCount",
                    "routeIndex", "routeName", "frontLine", "middleLine", "rearLine",
                    "totalMinDuration", "totalMaxDuration", "crossLinePenalty",
                    "premixGroup", "premixCabinet", "premixInLine", "premixOutLine", "premixStay", "premixAllowEarlyOut", "premixDirectionLock", "premixAllowMultiBatchInGroup",
                    "leafGroup", "leafCabinet", "leafInLine", "leafOutLine", "leafStay", "leafAllowEarlyOut", "leafDirectionLock", "leafAllowMultiBatchInGroup",
                    "silkGroup", "silkCabinet", "silkInLine", "silkOutLine", "silkStay", "silkFeederMode", "silkAllowMultiBatchInGroup",
                    "operationChain",
                    "rejectStage", "rejectCandidate", "rejectPremixGroup", "rejectPremixCabinet", "rejectLeafGroup", "rejectLeafCabinet", "rejectSilkGroup", "rejectSilkCabinet", "rejectReason"
            ));

            for (BatchJob job : problem.batchJobs) {
                if (job.routePlans != null) {
                    for (RoutePlan route : job.routePlans) {
                        RoutePlan.CabinetUse premix = firstUse(route, "PREMIX");
                        RoutePlan.CabinetUse leaf = firstUse(route, "LEAF_STORAGE");
                        RoutePlan.CabinetUse silk = firstUse(route, "SILK_STORAGE");
                        appendCsvRow(csv, List.of(
                                "ACCEPTED_ROUTE",
                                value(job.batchId), value(job.batchNo), value(job.batch == null ? null : job.batch.routeMode), value(job.batch == null ? null : job.batch.quantityKg),
                                value(job.rawCandidateCount), value(job.routePlans.size()),
                                value(route.routeIndex), value(route.routeName), value(route.frontLineCode), value(route.middleLineCode), value(route.rearLineCode),
                                value(route.totalMinDuration()), value(route.totalMaxDuration()), value(route.crossLinePenalty),
                                value(useGroup(premix)), value(useCabinet(premix)), value(useInputLine(premix)), value(useOutputLine(premix)), stayText(premix), value(useAllowEarlyOut(premix)), value(useDirectionLock(premix)), value(useAllowMultiBatch(premix)),
                                value(useGroup(leaf)), value(useCabinet(leaf)), value(useInputLine(leaf)), value(useOutputLine(leaf)), stayText(leaf), value(useAllowEarlyOut(leaf)), value(useDirectionLock(leaf)), value(useAllowMultiBatch(leaf)),
                                value(useGroup(silk)), value(useCabinet(silk)), value(useInputLine(silk)), value(useOutputLine(silk)), stayText(silk), value(useFeederMode(silk)), value(useAllowMultiBatch(silk)),
                                operationChain(route),
                                "", "", "", "", "", "", "", "", ""
                        ));
                    }
                }
                if (job.rejectReasons != null) {
                    for (RouteRejectReason reject : job.rejectReasons) {
                        appendCsvRow(csv, List.of(
                                "REJECTED_REASON",
                                value(job.batchId), value(job.batchNo), value(job.batch == null ? null : job.batch.routeMode), value(job.batch == null ? null : job.batch.quantityKg),
                                value(job.rawCandidateCount), value(job.routePlans == null ? 0 : job.routePlans.size()),
                                "", "", "", "", "",
                                "", "", "",
                                "", "", "", "", "", "", "", "",
                                "", "", "", "", "", "", "", "",
                                "", "", "", "", "", "", "",
                                "",
                                value(reject.stage), value(reject.candidateName), value(reject.premixGroupCode), value(reject.premixCabinetCode),
                                value(reject.leafGroupCode), value(reject.leafCabinetCode), value(reject.silkGroupCode), value(reject.silkCabinetCode), value(reject.reason)
                        ));
                    }
                }
            }
            Files.writeString(file, csv.toString(), StandardCharsets.UTF_8);
            return file;
        } catch (IOException ex) {
            throw new IllegalArgumentException("写入候选线路CSV失败：" + ex.getMessage(), ex);
        }
    }


    private Path writeSolveDebugCsv(ScheduleProblem problem,
                                    ScheduleSolution solution,
                                    CandidateRouteExportResponse response) {
        try {
            Path dir = solveDebugExportDir();
            Files.createDirectories(dir);
            String timestamp = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").format(LocalDateTime.now());
            String fileName = "solve-debug-" + timestamp + "-" + UUID.randomUUID().toString().substring(0, 8) + ".csv";
            Path file = dir.resolve(fileName);

            Map<Long, Integer> selectedRouteByBatch = new HashMap<>();
            if (solution.operations != null) {
                for (ScheduledOperation op : solution.operations) {
                    selectedRouteByBatch.putIfAbsent(op.batchId, op.routeIndex);
                }
            }

            StringBuilder csv = new StringBuilder();
            csv.append('﻿');
            appendCsvRow(csv, List.of(
                    "recordType", "solverStatus", "success", "objectiveValue", "makespanMinutes",
                    "batchId", "batchNo", "routeMode", "quantityKg",
                    "selectedRouteIndex", "routeIndex", "selected",
                    "routeName", "frontLine", "middleLine", "rearLine",
                    "totalMinDuration", "totalMaxDuration", "crossLinePenalty", "tieBreakerPenalty",
                    "premixGroup", "premixCabinet", "premixInLine", "premixOutLine", "premixStay", "premixAllowEarlyOut", "premixDirectionLock", "premixAllowMultiBatchInGroup",
                    "leafGroup", "leafCabinet", "leafInLine", "leafOutLine", "leafStay", "leafAllowEarlyOut", "leafDirectionLock", "leafAllowMultiBatchInGroup",
                    "silkGroup", "silkCabinet", "silkInLine", "silkOutLine", "silkStay", "silkFeederMode", "silkAllowMultiBatchInGroup",
                    "opIndex", "taskType", "taskName", "resourceKey", "cabinetRole", "cabinetGroup", "cabinet", "startMinute", "endMinute", "durationMin",
                    "occupancyKey", "inStartMinute", "inFinishMinute", "minOutMinute", "standardOutMinute", "maxOutMinute", "outStartMinute", "outFinishMinute", "releaseMinute",
                    "note"
            ));

            for (BatchJob job : problem.batchJobs) {
                Integer selectedRouteIndex = selectedRouteByBatch.get(job.batchId);
                if (job.routePlans != null) {
                    for (RoutePlan route : job.routePlans) {
                        boolean selected = selectedRouteIndex != null && selectedRouteIndex == route.routeIndex;
                        RoutePlan.CabinetUse premix = firstUse(route, "PREMIX");
                        RoutePlan.CabinetUse leaf = firstUse(route, "LEAF_STORAGE");
                        RoutePlan.CabinetUse silk = firstUse(route, "SILK_STORAGE");
                        appendCsvRow(csv, List.of(
                                selected ? "SELECTED_ROUTE" : "UNSELECTED_ROUTE",
                                value(solution.solverStatus), value(solution.success), value(solution.objectiveValue), value(solution.makespanMinutes),
                                value(job.batchId), value(job.batchNo), value(job.batch == null ? null : job.batch.routeMode), value(job.batch == null ? null : job.batch.quantityKg),
                                value(selectedRouteIndex), value(route.routeIndex), value(selected),
                                value(route.routeName), value(route.frontLineCode), value(route.middleLineCode), value(route.rearLineCode),
                                value(route.totalMinDuration()), value(route.totalMaxDuration()), value(route.crossLinePenalty), value(route.tieBreakerPenalty),
                                value(useGroup(premix)), value(useCabinet(premix)), value(useInputLine(premix)), value(useOutputLine(premix)), stayText(premix), value(useAllowEarlyOut(premix)), value(useDirectionLock(premix)), value(useAllowMultiBatch(premix)),
                                value(useGroup(leaf)), value(useCabinet(leaf)), value(useInputLine(leaf)), value(useOutputLine(leaf)), stayText(leaf), value(useAllowEarlyOut(leaf)), value(useDirectionLock(leaf)), value(useAllowMultiBatch(leaf)),
                                value(useGroup(silk)), value(useCabinet(silk)), value(useInputLine(silk)), value(useOutputLine(silk)), stayText(silk), value(useFeederMode(silk)), value(useAllowMultiBatch(silk)),
                                "", "", "", "", "", "", "", "", "", "",
                                "", "", "", "", "", "", "", "", "",
                                selected ? "最终选中线路" : "候选存在但未选中；未选中不等于被过滤，需要结合SELECTED_OPERATION和资源占用看目标函数/约束"
                        ));
                    }
                }
            }

            if (solution.operations != null) {
                for (ScheduledOperation op : solution.operations) {
                    appendCsvRow(csv, List.of(
                            "SELECTED_OPERATION",
                            value(solution.solverStatus), value(solution.success), value(solution.objectiveValue), value(solution.makespanMinutes),
                            value(op.batchId), value(op.batchNo), "", "",
                            value(selectedRouteByBatch.get(op.batchId)), value(op.routeIndex), "true",
                            "", "", "", "",
                            "", "", "", "",
                            "", "", "", "", "", "", "", "",
                            "", "", "", "", "", "", "", "",
                            "", "", "", "", "", "", "",
                            value(op.opIndex), value(op.taskType), value(op.taskName), value(op.resourceKey), value(op.cabinetRole), value(op.cabinetGroupCode), value(op.cabinetCode),
                            value(op.startMinute), value(op.endMinute), value(op.durationMin),
                            value(op.occupancyKey), "", "", "", "", "", "", "", "",
                            "最终解中的任务时间；startMinute/endMinute是相对planStartTime的分钟数"
                    ));
                }
            }

            if (solution.cabinetOccupancies != null) {
                for (ScheduleSolution.CabinetOccupancySlot slot : solution.cabinetOccupancies) {
                    appendCsvRow(csv, List.of(
                            "CABINET_OCCUPANCY",
                            value(solution.solverStatus), value(solution.success), value(solution.objectiveValue), value(solution.makespanMinutes),
                            value(slot.batchId), value(slot.batchNo), "", "",
                            value(selectedRouteByBatch.get(slot.batchId)), "", "true",
                            "", "", "", "",
                            "", "", "", "",
                            "", "", "", "", "", "", "", "",
                            "", "", "", "", "", "", "", "",
                            "", "", "", "", "", "", "",
                            "", "", "", "", value(slot.cabinetRole), value(slot.cabinetGroupCode), value(slot.cabinetCode), "", "", "",
                            value(slot.occupancyKey), value(slot.inStartMinute), value(slot.inFinishMinute), value(slot.minOutMinute), value(slot.standardOutMinute), value(slot.maxOutMinute), value(slot.outStartMinute), value(slot.outFinishMinute), value(slot.releaseMinute),
                            "柜位实际占用窗口；若1129.2空闲但未选，说明候选有但目标函数/其他资源导致未选"
                    ));
                }
            }

            if (!solution.success && solution.diagnostics != null) {
                for (String diagnostic : solution.diagnostics) {
                    appendCsvRow(csv, List.of(
                            "SOLVER_DIAGNOSTIC",
                            value(solution.solverStatus), value(solution.success), value(solution.objectiveValue), value(solution.makespanMinutes),
                            "", "", "", "",
                            "", "", "",
                            "", "", "", "",
                            "", "", "", "",
                            "", "", "", "", "", "", "", "",
                            "", "", "", "", "", "", "", "",
                            "", "", "", "", "", "", "",
                            "", "", "", "", "", "", "", "", "", "",
                            "", "", "", "", "", "", "", "", "",
                            diagnostic
                    ));
                }
            }

            Files.writeString(file, csv.toString(), StandardCharsets.UTF_8);
            return file;
        } catch (IOException ex) {
            throw new IllegalArgumentException("写入求解调试CSV失败：" + ex.getMessage(), ex);
        }
    }

    private Path solveDebugExportDir() {
        return Paths.get(System.getProperty("user.dir"), "solve-debug-export").toAbsolutePath().normalize();
    }

    private Path candidateRouteExportDir() {
        return Paths.get(System.getProperty("user.dir"), "candidate-route-export").toAbsolutePath().normalize();
    }

    private void appendCsvRow(StringBuilder csv, List<String> values) {
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) {
                csv.append(',');
            }
            csv.append(csvEscape(values.get(i)));
        }
        csv.append('\n');
    }

    private String csvEscape(String value) {
        String text = value == null ? "" : value;
        boolean quote = text.contains(",") || text.contains("\n") || text.contains("\r") || text.contains("\"");
        if (!quote) {
            return text;
        }
        return "\"" + text.replace("\"", "\"\"") + "\"";
    }

    private String value(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private RoutePlan.CabinetUse firstUse(RoutePlan route, String role) {
        if (route == null || route.cabinetUses == null) {
            return null;
        }
        for (RoutePlan.CabinetUse use : route.cabinetUses) {
            if (role.equals(use.cabinetRole)) {
                return use;
            }
        }
        return null;
    }

    private String useGroup(RoutePlan.CabinetUse use) { return use == null ? "" : value(use.cabinetGroupCode); }
    private String useCabinet(RoutePlan.CabinetUse use) { return use == null ? "" : value(use.cabinetCode); }
    private String useInputLine(RoutePlan.CabinetUse use) { return use == null ? "" : value(use.inputLineCode); }
    private String useOutputLine(RoutePlan.CabinetUse use) { return use == null ? "" : value(use.outputLineCode); }
    private boolean useAllowEarlyOut(RoutePlan.CabinetUse use) { return use != null && use.allowEarlyOut; }
    private boolean useDirectionLock(RoutePlan.CabinetUse use) { return use != null && use.directionLockEnabled; }
    private boolean useAllowMultiBatch(RoutePlan.CabinetUse use) { return use != null && use.groupAllowMultiBatch; }
    private boolean useFeederMode(RoutePlan.CabinetUse use) { return use != null && use.feederMode; }

    private String stayText(RoutePlan.CabinetUse use) {
        if (use == null) {
            return "";
        }
        return "min=" + use.minStayMin + ";standard=" + use.standardStayMin + ";max=" + use.maxStayMin;
    }

    private String operationChain(RoutePlan route) {
        if (route == null || route.operations == null) {
            return "";
        }
        List<String> parts = new ArrayList<>();
        for (OperationDef op : route.operations) {
            parts.add(op.opIndex + ":" + op.taskType + "/" + op.taskName
                    + "[" + value(op.resourceKey) + ",min=" + op.minDurationForModel()
                    + ",max=" + op.maxDurationForModel() + "]");
        }
        return String.join(" -> ", parts);
    }

    private List<ProductionBatch> loadBatchesForPreview(List<Long> requestBatchIds) {
        if (requestBatchIds == null || requestBatchIds.isEmpty()) {
            return scheduleConfigMapper.selectPendingBatches();
        }
        Set<Long> dedupe = new HashSet<>();
        List<Long> sortedIds = new ArrayList<>();
        for (Long id : requestBatchIds) {
            if (id == null || !dedupe.add(id)) {
                throw new IllegalArgumentException("batchIds 存在空值或重复ID：" + id);
            }
            sortedIds.add(id);
        }
        sortedIds.sort(Comparator.naturalOrder());
        List<ProductionBatch> loaded = scheduleConfigMapper.selectBatchesByIds(sortedIds);
        Map<Long, ProductionBatch> byId = new HashMap<>();
        for (ProductionBatch batch : loaded) {
            byId.put(batch.id, batch);
        }
        List<ProductionBatch> result = new ArrayList<>();
        for (Long id : sortedIds) {
            ProductionBatch batch = byId.get(id);
            if (batch == null) {
                throw new IllegalArgumentException("批次ID不存在：" + id);
            }
            result.add(batch);
        }
        return result;
    }

    private List<ProductionBatch> loadAndLockBatches(List<Long> requestBatchIds) {
        if (requestBatchIds == null || requestBatchIds.isEmpty()) {
            return scheduleConfigMapper.selectPendingBatchesForUpdate();
        }
        Set<Long> dedupe = new HashSet<>();
        List<Long> sortedIds = new ArrayList<>();
        for (Long id : requestBatchIds) {
            if (id == null || !dedupe.add(id)) {
                throw new IllegalArgumentException("batchIds 存在空值或重复ID：" + id);
            }
            sortedIds.add(id);
        }
        sortedIds.sort(Comparator.naturalOrder());
        List<ProductionBatch> loaded = scheduleConfigMapper.selectBatchesByIdsForUpdate(sortedIds);
        Map<Long, ProductionBatch> byId = new HashMap<>();
        for (ProductionBatch batch : loaded) {
            byId.put(batch.id, batch);
        }
        List<ProductionBatch> result = new ArrayList<>();
        for (Long id : sortedIds) {
            ProductionBatch batch = byId.get(id);
            if (batch == null) {
                throw new IllegalArgumentException("批次ID不存在：" + id);
            }
            result.add(batch);
        }
        return result;
    }

    private void assertAllNew(List<ProductionBatch> batches) {
        for (ProductionBatch batch : batches) {
            if (!"NEW".equals(batch.status)) {
                throw new IllegalArgumentException("批次" + batch.batchNo + "状态为" + batch.status + "，不能重复生成有效计划");
            }
        }
    }
}
