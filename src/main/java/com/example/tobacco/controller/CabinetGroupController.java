package com.example.tobacco.controller;

import com.example.tobacco.common.ApiResult;
import com.example.tobacco.entity.CabinetGroup;
import com.example.tobacco.mapper.CabinetGroupMapper;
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
 * 柜组配置管理控制器，提供预混柜、储叶柜、贮丝柜等柜组 CRUD。
 */
@Tag(name = "柜组配置管理", description = "各种柜组参数增删改查")
@RestController
@RequestMapping("/api/cabinet-groups")
public class CabinetGroupController {

    private final CabinetGroupMapper mapper;

    /**
     * 构造函数，注入柜组 Mapper。
     *
     * @param mapper 柜组 Mapper
     */
    public CabinetGroupController(CabinetGroupMapper mapper) {
        this.mapper = mapper;
    }

    /**
     * 查询柜组列表。
     *
     * @param cabinetTypeId 柜位类型ID，可为空
     * @param keyword 柜组编码关键词，可为空
     * @return 柜组列表
     */
    @Operation(summary = "查询柜组列表", description = "支持按柜位类型和柜组编码查询")
    @GetMapping
    public ApiResult<List<CabinetGroup>> list(@RequestParam(required = false) Long cabinetTypeId,
                                              @RequestParam(required = false) String keyword) {
        // 按柜位类型和关键词筛选柜组配置。
        return ApiResult.success(mapper.selectList(cabinetTypeId, keyword));
    }

    /**
     * 根据 ID 查询柜组详情。
     *
     * @param id 主键ID
     * @return 柜组详情
     */
    @Operation(summary = "查询柜组详情", description = "根据柜组 ID 查询单条柜组配置")
    @GetMapping("/{id}")
    public ApiResult<CabinetGroup> detail(@PathVariable Long id) {
        // 按主键读取柜组配置。
        return ApiResult.success(mapper.selectById(id));
    }

    /**
     * 新增柜组配置。
     *
     * @param item 柜组请求体
     * @return 新增后的柜组
     */
    @Operation(summary = "新增柜组", description = "新增预混柜、储叶柜或贮丝柜柜组参数")
    @PostMapping
    public ApiResult<CabinetGroup> create(@RequestBody CabinetGroup item) {
        // 插入柜组配置，主键由数据库生成。
        mapper.insert(item);
        return ApiResult.success(item);
    }

    /**
     * 修改柜组配置。
     *
     * @param id 主键ID
     * @param item 柜组请求体
     * @return 修改后的柜组
     */
    @Operation(summary = "修改柜组", description = "根据 ID 修改柜组容量、速度、锁定规则等参数")
    @PutMapping("/{id}")
    public ApiResult<CabinetGroup> update(@PathVariable Long id, @RequestBody CabinetGroup item) {
        // 以路径 ID 为准进行更新。
        item.id = id;
        mapper.updateById(item);
        return ApiResult.success(mapper.selectById(id));
    }

    /**
     * 删除柜组配置。
     *
     * @param id 主键ID
     * @return 删除结果
     */
    @Operation(summary = "删除柜组", description = "根据 ID 删除柜组；如果已有柜位引用，数据库会阻止删除")
    @DeleteMapping("/{id}")
    public ApiResult<Void> delete(@PathVariable Long id) {
        // 按主键删除柜组配置。
        mapper.deleteById(id);
        return ApiResult.success();
    }
}
