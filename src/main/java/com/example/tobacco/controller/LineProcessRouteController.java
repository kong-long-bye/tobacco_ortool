package com.example.tobacco.controller;

import com.example.tobacco.common.ApiResult;
import com.example.tobacco.entity.LineProcessRoute;
import com.example.tobacco.mapper.LineProcessRouteMapper;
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
 * 线路工艺路线管理控制器，提供 A/B 线工艺顺序和产能 CRUD。
 */
@Tag(name = "线路工艺路线管理", description = "A/B线工艺顺序和生产能力增删改查")
@RestController
@RequestMapping("/api/line-routes")
public class LineProcessRouteController {

    private final LineProcessRouteMapper mapper;

    /**
     * 构造函数，注入线路工艺路线 Mapper。
     *
     * @param mapper 线路工艺路线 Mapper
     */
    public LineProcessRouteController(LineProcessRouteMapper mapper) {
        this.mapper = mapper;
    }

    /**
     * 查询线路工艺路线列表。
     *
     * @param lineId 线路ID，可为空
     * @return 线路工艺路线列表
     */
    @Operation(summary = "查询线路工艺路线列表", description = "可按 lineId 查询某条线路的工艺路线")
    @GetMapping
    public ApiResult<List<LineProcessRoute>> list(@RequestParam(required = false) Long lineId) {
        // 按线路过滤工艺路线，lineId 为空时查询全部。
        return ApiResult.success(mapper.selectList(lineId));
    }

    /**
     * 根据 ID 查询线路工艺路线详情。
     *
     * @param id 主键ID
     * @return 线路工艺路线详情
     */
    @Operation(summary = "查询线路工艺路线详情", description = "根据路线 ID 查询单条线路工艺记录")
    @GetMapping("/{id}")
    public ApiResult<LineProcessRoute> detail(@PathVariable Long id) {
        // 根据主键读取路线配置。
        return ApiResult.success(mapper.selectById(id));
    }

    /**
     * 新增线路工艺路线。
     *
     * @param item 线路工艺路线请求体
     * @return 新增后的线路工艺路线
     */
    @Operation(summary = "新增线路工艺路线", description = "新增线路的工序节点、顺序和产能")
    @PostMapping
    public ApiResult<LineProcessRoute> create(@RequestBody LineProcessRoute item) {
        // 插入路线配置，主键由数据库生成。
        mapper.insert(item);
        return ApiResult.success(item);
    }

    /**
     * 修改线路工艺路线。
     *
     * @param id 主键ID
     * @param item 线路工艺路线请求体
     * @return 修改后的线路工艺路线
     */
    @Operation(summary = "修改线路工艺路线", description = "根据 ID 修改线路工序顺序、节点或产能")
    @PutMapping("/{id}")
    public ApiResult<LineProcessRoute> update(@PathVariable Long id, @RequestBody LineProcessRoute item) {
        // 使用路径 ID 作为更新主键。
        item.id = id;
        mapper.updateById(item);
        return ApiResult.success(mapper.selectById(id));
    }

    /**
     * 删除线路工艺路线。
     *
     * @param id 主键ID
     * @return 删除结果
     */
    @Operation(summary = "删除线路工艺路线", description = "根据 ID 删除线路工艺路线")
    @DeleteMapping("/{id}")
    public ApiResult<Void> delete(@PathVariable Long id) {
        // 按主键删除路线配置。
        mapper.deleteById(id);
        return ApiResult.success();
    }
}
