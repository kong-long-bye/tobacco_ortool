package com.example.tobacco.controller;

import com.example.tobacco.common.ApiResult;
import com.example.tobacco.entity.BatchCabinetRule;
import com.example.tobacco.mapper.BatchCabinetRuleMapper;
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
 * 批次-柜子限制管理控制器，提供批次与柜位类型规则 CRUD。
 */
@Tag(name = "批次-柜子限制管理", description = "批次与柜位类型停留规则增删改查")
@RestController
@RequestMapping("/api/batch-cabinet-rules")
public class BatchCabinetRuleController {

    private final BatchCabinetRuleMapper mapper;

    /**
     * 构造函数，注入批次-柜子限制 Mapper。
     *
     * @param mapper 批次-柜子限制 Mapper
     */
    public BatchCabinetRuleController(BatchCabinetRuleMapper mapper) {
        this.mapper = mapper;
    }

    /**
     * 查询批次-柜子限制列表。
     *
     * @param batchId 批次ID，可为空
     * @param cabinetTypeId 柜位类型ID，可为空
     * @return 批次-柜子限制列表
     */
    @Operation(summary = "查询批次-柜子限制列表", description = "支持按批次 ID 和柜位类型 ID 查询")
    @GetMapping
    public ApiResult<List<BatchCabinetRule>> list(@RequestParam(required = false) Long batchId,
                                                  @RequestParam(required = false) Long cabinetTypeId) {
        // 查询规则列表，两个参数都为空时返回全部规则。
        return ApiResult.success(mapper.selectList(batchId, cabinetTypeId));
    }

    /**
     * 根据 ID 查询批次-柜子限制详情。
     *
     * @param id 主键ID
     * @return 批次-柜子限制详情
     */
    @Operation(summary = "查询批次-柜子限制详情", description = "根据规则 ID 查询单条停留限制")
    @GetMapping("/{id}")
    public ApiResult<BatchCabinetRule> detail(@PathVariable Long id) {
        // 按主键读取规则详情。
        return ApiResult.success(mapper.selectById(id));
    }

    /**
     * 新增批次-柜子限制。
     *
     * @param item 批次-柜子限制请求体
     * @return 新增后的批次-柜子限制
     */
    @Operation(summary = "新增批次-柜子限制", description = "新增批次在某类柜中的最小、标准、最大停留时间")
    @PostMapping
    public ApiResult<BatchCabinetRule> create(@RequestBody BatchCabinetRule item) {
        // 插入批次柜子规则，唯一性由数据库约束保证。
        mapper.insert(item);
        return ApiResult.success(item);
    }

    /**
     * 修改批次-柜子限制。
     *
     * @param id 主键ID
     * @param item 批次-柜子限制请求体
     * @return 修改后的批次-柜子限制
     */
    @Operation(summary = "修改批次-柜子限制", description = "根据 ID 修改批次柜子停留规则")
    @PutMapping("/{id}")
    public ApiResult<BatchCabinetRule> update(@PathVariable Long id, @RequestBody BatchCabinetRule item) {
        // 用路径 ID 定位规则并更新。
        item.id = id;
        mapper.updateById(item);
        return ApiResult.success(mapper.selectById(id));
    }

    /**
     * 删除批次-柜子限制。
     *
     * @param id 主键ID
     * @return 删除结果
     */
    @Operation(summary = "删除批次-柜子限制", description = "根据 ID 删除一条批次柜子限制")
    @DeleteMapping("/{id}")
    public ApiResult<Void> delete(@PathVariable Long id) {
        // 按主键删除规则。
        mapper.deleteById(id);
        return ApiResult.success();
    }
}
