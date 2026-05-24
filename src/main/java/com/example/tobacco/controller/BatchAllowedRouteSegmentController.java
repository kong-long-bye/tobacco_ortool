package com.example.tobacco.controller;

import com.example.tobacco.common.ApiResult;
import com.example.tobacco.entity.BatchAllowedRouteSegment;
import com.example.tobacco.mapper.BatchAllowedRouteSegmentMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 批次可用线路片段管理控制器，提供批次可走 A/B 线路片段 CRUD。
 */
@Tag(name = "批次可用线路片段管理", description = "批次可用线路片段增删改查")
@RestController
@RequestMapping("/api/batch-route-segments")
public class BatchAllowedRouteSegmentController {

    private final BatchAllowedRouteSegmentMapper mapper;

    /**
     * 构造函数，注入批次可用线路片段 Mapper。
     *
     * @param mapper 批次可用线路片段 Mapper
     */
    public BatchAllowedRouteSegmentController(BatchAllowedRouteSegmentMapper mapper) {
        this.mapper = mapper;
    }

    /**
     * 查询批次可用线路片段列表。
     *
     * @param batchId 批次ID，可为空
     * @param lineId 线路ID，可为空
     * @return 批次可用线路片段列表
     */
    @Operation(summary = "查询批次可用线路片段列表", description = "支持按批次 ID 和线路 ID 查询")
    @GetMapping
    public ApiResult<List<BatchAllowedRouteSegment>> list(@RequestParam(required = false) Long batchId,
                                                          @RequestParam(required = false) Long lineId) {
        // 查询批次可用线路片段。
        return ApiResult.success(mapper.selectList(batchId, lineId));
    }

    /**
     * 根据 ID 查询批次可用线路片段详情。
     *
     * @param id 主键ID
     * @return 批次可用线路片段详情
     */
    @Operation(summary = "查询批次可用线路片段详情", description = "根据 ID 查询单条批次可用线路片段")
    @GetMapping("/{id}")
    public ApiResult<BatchAllowedRouteSegment> detail(@PathVariable Long id) {
        // 按主键读取批次可用线路片段。
        return ApiResult.success(mapper.selectById(id));
    }

    /**
     * 新增批次可用线路片段。
     *
     * @param item 批次可用线路片段请求体
     * @return 新增后的批次可用线路片段
     */
    @Operation(summary = "新增批次可用线路片段", description = "新增批次可使用的线路和路线片段")
    @PostMapping
    public ApiResult<BatchAllowedRouteSegment> create(@RequestBody BatchAllowedRouteSegment item) {
        // 插入批次可用线路片段。
        mapper.insert(item);
        return ApiResult.success(item);
    }

    /**
     * 修改批次可用线路片段。
     *
     * @param id 主键ID
     * @param item 批次可用线路片段请求体
     * @return 修改后的批次可用线路片段
     */
    @Operation(summary = "修改批次可用线路片段", description = "根据 ID 修改批次可走线路或片段范围")
    @PutMapping("/{id}")
    public ApiResult<BatchAllowedRouteSegment> update(@PathVariable Long id, @RequestBody BatchAllowedRouteSegment item) {
        // 以路径 ID 为准更新数据。
        item.id = id;
        mapper.updateById(item);
        return ApiResult.success(mapper.selectById(id));
    }

    /**
     * 删除批次可用线路片段。
     *
     * @param id 主键ID
     * @return 删除结果
     */
    @Operation(summary = "删除批次可用线路片段", description = "根据 ID 删除批次可用线路片段")
    @DeleteMapping("/{id}")
    public ApiResult<Void> delete(@PathVariable Long id) {
        // 按主键删除批次可用线路片段。
        mapper.deleteById(id);
        return ApiResult.success();
    }
}
