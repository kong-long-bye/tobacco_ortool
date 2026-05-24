package com.example.tobacco.controller;

import com.example.tobacco.common.ApiResult;
import com.example.tobacco.entity.Cabinet;
import com.example.tobacco.mapper.CabinetMapper;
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
 * 柜位管理控制器，提供单个柜位 CRUD。
 */
@Tag(name = "柜位管理", description = "单个柜位增删改查")
@RestController
@RequestMapping("/api/cabinets")
public class CabinetController {

    private final CabinetMapper mapper;

    /**
     * 构造函数，注入柜位 Mapper。
     *
     * @param mapper 柜位 Mapper
     */
    public CabinetController(CabinetMapper mapper) {
        this.mapper = mapper;
    }

    /**
     * 查询柜位列表。
     *
     * @param cabinetGroupId 柜组ID，可为空
     * @param keyword 柜位编码或名称关键词，可为空
     * @return 柜位列表
     */
    @Operation(summary = "查询柜位列表", description = "支持按柜组 ID、柜位编码或柜位名称查询")
    @GetMapping
    public ApiResult<List<Cabinet>> list(@RequestParam(required = false) Long cabinetGroupId,
                                         @RequestParam(required = false) String keyword) {
        // 根据柜组和关键词查询柜位。
        return ApiResult.success(mapper.selectList(cabinetGroupId, keyword));
    }

    /**
     * 根据 ID 查询柜位详情。
     *
     * @param id 主键ID
     * @return 柜位详情
     */
    @Operation(summary = "查询柜位详情", description = "根据柜位 ID 查询单个柜位")
    @GetMapping("/{id}")
    public ApiResult<Cabinet> detail(@PathVariable Long id) {
        // 按主键读取柜位详情。
        return ApiResult.success(mapper.selectById(id));
    }

    /**
     * 新增柜位。
     *
     * @param item 柜位请求体
     * @return 新增后的柜位
     */
    @Operation(summary = "新增柜位", description = "新增某个柜组下的单个柜位")
    @PostMapping
    public ApiResult<Cabinet> create(@RequestBody Cabinet item) {
        // 插入柜位，数据库生成主键。
        mapper.insert(item);
        return ApiResult.success(item);
    }

    /**
     * 修改柜位。
     *
     * @param id 主键ID
     * @param item 柜位请求体
     * @return 修改后的柜位
     */
    @Operation(summary = "修改柜位", description = "根据 ID 修改柜位编码、名称、顺序或启用状态")
    @PutMapping("/{id}")
    public ApiResult<Cabinet> update(@PathVariable Long id, @RequestBody Cabinet item) {
        // 路径 ID 优先，避免误改其他柜位。
        item.id = id;
        mapper.updateById(item);
        return ApiResult.success(mapper.selectById(id));
    }

    /**
     * 删除柜位。
     *
     * @param id 主键ID
     * @return 删除结果
     */
    @Operation(summary = "删除柜位", description = "根据 ID 删除柜位；如果已有排班占用引用，数据库会阻止删除")
    @DeleteMapping("/{id}")
    public ApiResult<Void> delete(@PathVariable Long id) {
        // 按主键删除柜位。
        mapper.deleteById(id);
        return ApiResult.success();
    }
}
