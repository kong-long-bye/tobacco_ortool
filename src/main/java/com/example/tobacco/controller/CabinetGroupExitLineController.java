package com.example.tobacco.controller;

import com.example.tobacco.common.ApiResult;
import com.example.tobacco.entity.CabinetGroupExitLine;
import com.example.tobacco.mapper.CabinetGroupExitLineMapper;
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
 * 柜组可出线路管理控制器，提供柜组出线规则 CRUD。
 */
@Tag(name = "柜组可出线路管理", description = "柜组可出线路增删改查")
@RestController
@RequestMapping("/api/cabinet-group-exit-lines")
public class CabinetGroupExitLineController {

    private final CabinetGroupExitLineMapper mapper;

    /**
     * 构造函数，注入柜组可出线路 Mapper。
     *
     * @param mapper 柜组可出线路 Mapper
     */
    public CabinetGroupExitLineController(CabinetGroupExitLineMapper mapper) {
        this.mapper = mapper;
    }

    /**
     * 查询柜组可出线路列表。
     *
     * @param cabinetGroupId 柜组ID，可为空
     * @return 柜组可出线路列表
     */
    @Operation(summary = "查询柜组可出线路列表", description = "支持按柜组 ID 查询该柜组可出线路")
    @GetMapping
    public ApiResult<List<CabinetGroupExitLine>> list(@RequestParam(required = false) Long cabinetGroupId) {
        // 查询柜组出线配置。
        return ApiResult.success(mapper.selectList(cabinetGroupId));
    }

    /**
     * 根据 ID 查询柜组可出线路详情。
     *
     * @param id 主键ID
     * @return 柜组可出线路详情
     */
    @Operation(summary = "查询柜组可出线路详情", description = "根据 ID 查询单条出线规则")
    @GetMapping("/{id}")
    public ApiResult<CabinetGroupExitLine> detail(@PathVariable Long id) {
        // 按主键读取出线规则。
        return ApiResult.success(mapper.selectById(id));
    }

    /**
     * 新增柜组可出线路。
     *
     * @param item 柜组可出线路请求体
     * @return 新增后的柜组可出线路
     */
    @Operation(summary = "新增柜组可出线路", description = "新增柜组与可出线路的关系")
    @PostMapping
    public ApiResult<CabinetGroupExitLine> create(@RequestBody CabinetGroupExitLine item) {
        // 插入柜组出线关系。
        mapper.insert(item);
        return ApiResult.success(item);
    }

    /**
     * 修改柜组可出线路。
     *
     * @param id 主键ID
     * @param item 柜组可出线路请求体
     * @return 修改后的柜组可出线路
     */
    @Operation(summary = "修改柜组可出线路", description = "根据 ID 修改柜组出线关系")
    @PutMapping("/{id}")
    public ApiResult<CabinetGroupExitLine> update(@PathVariable Long id, @RequestBody CabinetGroupExitLine item) {
        // 路径 ID 作为更新主键。
        item.id = id;
        mapper.updateById(item);
        return ApiResult.success(mapper.selectById(id));
    }

    /**
     * 删除柜组可出线路。
     *
     * @param id 主键ID
     * @return 删除结果
     */
    @Operation(summary = "删除柜组可出线路", description = "根据 ID 删除柜组出线关系")
    @DeleteMapping("/{id}")
    public ApiResult<Void> delete(@PathVariable Long id) {
        // 按主键删除出线规则。
        mapper.deleteById(id);
        return ApiResult.success();
    }
}
