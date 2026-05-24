package com.example.tobacco.controller;

import com.example.tobacco.common.ApiResult;
import com.example.tobacco.entity.CabinetType;
import com.example.tobacco.mapper.CabinetTypeMapper;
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
 * 柜位类型管理控制器，提供预混柜、储叶柜、贮丝柜类型 CRUD。
 */
@Tag(name = "柜位类型管理", description = "柜位类型及其前后置工序增删改查")
@RestController
@RequestMapping("/api/cabinet-types")
public class CabinetTypeController {

    private final CabinetTypeMapper mapper;

    /**
     * 构造函数，注入柜位类型 Mapper。
     *
     * @param mapper 柜位类型 Mapper
     */
    public CabinetTypeController(CabinetTypeMapper mapper) {
        this.mapper = mapper;
    }

    /**
     * 查询柜位类型列表。
     *
     * @param keyword 类型编码或名称关键词，可为空
     * @return 柜位类型列表
     */
    @Operation(summary = "查询柜位类型列表", description = "支持按类型编码或类型名称模糊查询")
    @GetMapping
    public ApiResult<List<CabinetType>> list(@RequestParam(required = false) String keyword) {
        // 查询柜位类型，keyword 为空时返回全部。
        return ApiResult.success(mapper.selectList(keyword));
    }

    /**
     * 根据 ID 查询柜位类型详情。
     *
     * @param id 主键ID
     * @return 柜位类型详情
     */
    @Operation(summary = "查询柜位类型详情", description = "根据 ID 查询单条柜位类型")
    @GetMapping("/{id}")
    public ApiResult<CabinetType> detail(@PathVariable Long id) {
        // 按主键读取柜位类型。
        return ApiResult.success(mapper.selectById(id));
    }

    /**
     * 新增柜位类型。
     *
     * @param item 柜位类型请求体
     * @return 新增后的柜位类型
     */
    @Operation(summary = "新增柜位类型", description = "新增柜位类型及前后置工序配置")
    @PostMapping
    public ApiResult<CabinetType> create(@RequestBody CabinetType item) {
        // 插入柜位类型，数据库生成主键。
        mapper.insert(item);
        return ApiResult.success(item);
    }

    /**
     * 修改柜位类型。
     *
     * @param id 主键ID
     * @param item 柜位类型请求体
     * @return 修改后的柜位类型
     */
    @Operation(summary = "修改柜位类型", description = "根据 ID 修改柜位类型名称和前后置工序")
    @PutMapping("/{id}")
    public ApiResult<CabinetType> update(@PathVariable Long id, @RequestBody CabinetType item) {
        // 以路径 ID 为更新主键。
        item.id = id;
        mapper.updateById(item);
        return ApiResult.success(mapper.selectById(id));
    }

    /**
     * 删除柜位类型。
     *
     * @param id 主键ID
     * @return 删除结果
     */
    @Operation(summary = "删除柜位类型", description = "根据 ID 删除柜位类型；如果已有柜组引用，数据库会阻止删除")
    @DeleteMapping("/{id}")
    public ApiResult<Void> delete(@PathVariable Long id) {
        // 按主键删除柜位类型。
        mapper.deleteById(id);
        return ApiResult.success();
    }
}
