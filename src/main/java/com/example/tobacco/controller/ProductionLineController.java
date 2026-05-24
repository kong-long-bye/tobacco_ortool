package com.example.tobacco.controller;

import com.example.tobacco.common.ApiResult;
import com.example.tobacco.entity.ProductionLine;
import com.example.tobacco.mapper.ProductionLineMapper;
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
 * A/B 线路管理控制器，提供生产线基础信息 CRUD。
 */
@Tag(name = "A/B线路管理", description = "生产线基础信息增删改查")
@RestController
@RequestMapping("/api/lines")
public class ProductionLineController {

    private final ProductionLineMapper mapper;

    /**
     * 构造函数，注入生产线 Mapper。
     *
     * @param mapper 生产线 Mapper
     */
    public ProductionLineController(ProductionLineMapper mapper) {
        this.mapper = mapper;
    }

    /**
     * 查询生产线列表。
     *
     * @param keyword 线路编码或名称关键词，可为空
     * @return 生产线列表
     */
    @Operation(summary = "查询生产线列表", description = "支持按线路编码或线路名称模糊查询")
    @GetMapping
    public ApiResult<List<ProductionLine>> list(@RequestParam(required = false) String keyword) {
        // 直接调用 Mapper 查询列表，保持接口逻辑简洁。
        return ApiResult.success(mapper.selectList(keyword));
    }

    /**
     * 根据 ID 查询生产线详情。
     *
     * @param id 主键ID
     * @return 生产线详情
     */
    @Operation(summary = "查询生产线详情", description = "根据生产线 ID 查询单条记录")
    @GetMapping("/{id}")
    public ApiResult<ProductionLine> detail(@PathVariable Long id) {
        // 根据主键读取生产线记录。
        return ApiResult.success(mapper.selectById(id));
    }

    /**
     * 新增生产线。
     *
     * @param item 生产线请求体
     * @return 新增后的生产线
     */
    @Operation(summary = "新增生产线", description = "新增 A线、B线等生产线基础信息")
    @PostMapping
    public ApiResult<ProductionLine> create(@RequestBody ProductionLine item) {
        // 插入后 MyBatis 会回填自增主键。
        mapper.insert(item);
        return ApiResult.success(item);
    }

    /**
     * 修改生产线。
     *
     * @param id 主键ID
     * @param item 生产线请求体
     * @return 修改后的生产线
     */
    @Operation(summary = "修改生产线", description = "根据 ID 修改生产线基础信息")
    @PutMapping("/{id}")
    public ApiResult<ProductionLine> update(@PathVariable Long id, @RequestBody ProductionLine item) {
        // 以路径 ID 为准，避免请求体 ID 和路径 ID 不一致。
        item.id = id;
        mapper.updateById(item);
        return ApiResult.success(mapper.selectById(id));
    }

    /**
     * 删除生产线。
     *
     * @param id 主键ID
     * @return 删除结果
     */
    @Operation(summary = "删除生产线", description = "根据 ID 删除生产线；如果已有线路工艺引用，数据库会阻止删除")
    @DeleteMapping("/{id}")
    public ApiResult<Void> delete(@PathVariable Long id) {
        // 直接按主键删除记录。
        mapper.deleteById(id);
        return ApiResult.success();
    }
}
