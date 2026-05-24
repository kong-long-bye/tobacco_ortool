package com.example.tobacco.controller;

import com.example.tobacco.common.ApiResult;
import com.example.tobacco.dto.CandidateRouteExportResponse;
import com.example.tobacco.dto.ScheduleGenerateRequest;
import com.example.tobacco.dto.ScheduleGenerateResponse;
import com.example.tobacco.entity.SchedulePlan;
import com.example.tobacco.entity.ScheduleTask;
import com.example.tobacco.schedule.ScheduleGenerateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 排班计划控制器，提供排班生成和任务查询接口。
 */
@Tag(name = "排班计划", description = "排班计划生成与任务查询")
@RestController
@RequestMapping("/api/schedule-plans")
public class SchedulePlanController {
    private final ScheduleGenerateService scheduleGenerateService;

    /**
     * 构造函数，注入排班生成服务。
     *
     * @param scheduleGenerateService 排班生成服务
     */
    public SchedulePlanController(ScheduleGenerateService scheduleGenerateService) {
        this.scheduleGenerateService = scheduleGenerateService;
    }

    /**
     * 查询排班计划列表。
     *
     * @return 排班计划列表
     */
    @Operation(summary = "查询排班计划列表", description = "查询已经生成或保存的 schedule_plan 列表")
    @GetMapping
    public ApiResult<List<SchedulePlan>> listPlans() {
        return ApiResult.success(scheduleGenerateService.listPlans());
    }

    /**
     * 生成排班计划。
     *
     * @param request 计划名称、开始时间和批次ID列表；batchIds为空时读取待排产批次
     * @return 排班计划生成结果
     */
    @Operation(summary = "生成排班计划", description = "使用 OR-Tools CP-SAT 对 batchIds 批次集合做全局优化排班；batchIds 不表示顺序")
    @PostMapping("/generate")
    public ApiResult<ScheduleGenerateResponse> generate(@RequestBody ScheduleGenerateRequest request) {
        return ApiResult.success(scheduleGenerateService.generate(request));
    }

    /**
     * 导出候选线路CSV。
     *
     * @param request 计划开始时间和批次ID列表；batchIds为空时读取 NEW 状态批次
     * @return CSV 文件名、下载地址和每批候选摘要
     */
    @Operation(summary = "导出候选线路", description = "只展开候选线路到具体柜位并生成CSV，不执行OR-Tools、不落库、不修改批次状态")
    @PostMapping("/candidate-routes/export")
    public ApiResult<CandidateRouteExportResponse> exportCandidateRoutes(@RequestBody ScheduleGenerateRequest request) {
        return ApiResult.success(scheduleGenerateService.exportCandidateRoutes(request));
    }

    /**
     * 下载候选线路CSV。
     *
     * @param fileName exportCandidateRoutes 返回的 fileName
     * @return CSV 文件
     */
    @Operation(summary = "下载候选线路CSV", description = "下载候选线路导出接口生成的CSV文件")
    @GetMapping("/candidate-routes/files/{fileName:.+}")
    public ResponseEntity<Resource> downloadCandidateRouteFile(@PathVariable String fileName) {
        Resource resource = scheduleGenerateService.loadCandidateRouteExportFile(fileName);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + resource.getFilename() + "\"")
                .body(resource);
    }


    /**
     * 导出求解后的线路选择调试CSV。
     *
     * @param request 计划开始时间和批次ID列表；batchIds为空时读取 NEW 状态批次
     * @return CSV 文件名、下载地址和求解摘要
     */
    @Operation(summary = "导出求解线路选择", description = "构建候选线路并运行OR-Tools，导出最终选中线路、未选候选线路、任务时间和柜位占用；不落库、不修改批次状态")
    @PostMapping("/solve-debug/export")
    public ApiResult<CandidateRouteExportResponse> exportSolveDebug(@RequestBody ScheduleGenerateRequest request) {
        return ApiResult.success(scheduleGenerateService.exportSolveDebug(request));
    }

    /**
     * 下载求解调试CSV。
     *
     * @param fileName exportSolveDebug 返回的 fileName
     * @return CSV 文件
     */
    @Operation(summary = "下载求解调试CSV", description = "下载求解线路选择导出接口生成的CSV文件")
    @GetMapping("/solve-debug/files/{fileName:.+}")
    public ResponseEntity<Resource> downloadSolveDebugFile(@PathVariable String fileName) {
        Resource resource = scheduleGenerateService.loadSolveDebugExportFile(fileName);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + resource.getFilename() + "\"")
                .body(resource);
    }

    /**
     * 查询排班计划任务列表。
     *
     * @param planId 排班计划ID
     * @return 该计划下的排班任务列表
     */
    @Operation(summary = "查询排班任务", description = "根据排班计划ID查询 schedule_task 任务链")
    @GetMapping("/{planId}/tasks")
    public ApiResult<List<ScheduleTask>> listTasks(@PathVariable Long planId) {
        return ApiResult.success(scheduleGenerateService.listTasks(planId));
    }

    /**
     * 删除排班计划。
     *
     * @param planId 排班计划ID
     * @return 删除结果
     */
    @Operation(summary = "删除排班计划", description = "删除 schedule_plan，并同步删除该计划下的 schedule_task、cabinet_occupancy，恢复批次状态")
    @DeleteMapping("/{planId}")
    public ApiResult<Void> deletePlan(@PathVariable Long planId) {
        scheduleGenerateService.deletePlan(planId);
        return ApiResult.success();
    }
}
