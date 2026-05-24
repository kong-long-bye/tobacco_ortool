package com.example.tobacco.controller;

import com.example.tobacco.common.ApiResult;
import com.example.tobacco.entity.ProductionBatch;
import com.example.tobacco.mapper.ProductionBatchMapper;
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
 * 批次管理控制器，提供批次信息 CRUD。
 */
@Tag(name = "批次管理", description = "生产批次信息增删改查")
@RestController
@RequestMapping("/api/batches")
public class ProductionBatchController {

    private final ProductionBatchMapper mapper;

    /**
     * 构造函数，注入批次 Mapper。
     *
     * @param mapper 批次 Mapper
     */
    public ProductionBatchController(ProductionBatchMapper mapper) {
        this.mapper = mapper;
    }

    /**
     * 查询批次列表。
     *
     * @param keyword 批次号或牌号关键词，可为空
     * @return 批次列表
     */
    @Operation(summary = "查询批次列表", description = "支持按批次号或牌号模糊查询")
    @GetMapping
    public ApiResult<List<ProductionBatch>> list(@RequestParam(required = false) String keyword) {
        // 查询批次列表，keyword 为空时返回全部批次。
        return ApiResult.success(mapper.selectList(keyword));
    }

    /**
     * 根据 ID 查询批次详情。
     *
     * @param id 主键ID
     * @return 批次详情
     */
    @Operation(summary = "查询批次详情", description = "根据批次 ID 查询单条批次记录")
    @GetMapping("/{id}")
    public ApiResult<ProductionBatch> detail(@PathVariable Long id) {
        // 按主键读取批次详情。
        return ApiResult.success(mapper.selectById(id));
    }

    /**
     * 新增批次。
     *
     * @param item 批次请求体
     * @return 新增后的批次
     */
    @Operation(summary = "新增批次", description = "新增批次号、数量、牌号和线路模式")
    @PostMapping
    public ApiResult<ProductionBatch> create(@RequestBody ProductionBatch item) {
        // 插入批次，默认状态由 XML 中的 COALESCE 处理。
        mapper.insert(item);
        return ApiResult.success(item);
    }

    /**
     * 修改批次。
     *
     * @param id 主键ID
     * @param item 批次请求体
     * @return 修改后的批次
     */
    @Operation(summary = "修改批次", description = "根据 ID 修改批次基础信息")
    @PutMapping("/{id}")
    public ApiResult<ProductionBatch> update(@PathVariable Long id, @RequestBody ProductionBatch item) {
        // 路径 ID 作为唯一更新依据。
        item.id = id;
        mapper.updateById(item);
        return ApiResult.success(mapper.selectById(id));
    }

    /**
     * 删除批次。
     *
     * @param id 主键ID
     * @return 删除结果
     */
    @Operation(summary = "删除批次", description = "根据 ID 删除批次；如果已有柜子规则引用，数据库会阻止删除")
    @DeleteMapping("/{id}")
    public ApiResult<Void> delete(@PathVariable Long id) {
        // 按主键删除批次记录。
        mapper.deleteById(id);
        return ApiResult.success();
    }
}
