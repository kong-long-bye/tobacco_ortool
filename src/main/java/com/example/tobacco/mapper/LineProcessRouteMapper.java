package com.example.tobacco.mapper;

import com.example.tobacco.entity.LineProcessRoute;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 线路工艺路线 Mapper。
 */
@Mapper
public interface LineProcessRouteMapper {

    /**
     * 查询线路工艺路线列表。
     *
     * @param lineId 线路ID，可为空
     * @return 线路工艺路线列表
     */
    List<LineProcessRoute> selectList(@Param("lineId") Long lineId);

    /**
     * 根据主键查询线路工艺路线。
     *
     * @param id 主键ID
     * @return 线路工艺路线信息
     */
    LineProcessRoute selectById(@Param("id") Long id);

    /**
     * 新增线路工艺路线。
     *
     * @param item 线路工艺路线信息
     * @return 影响行数
     */
    int insert(LineProcessRoute item);

    /**
     * 根据主键更新线路工艺路线。
     *
     * @param item 线路工艺路线信息
     * @return 影响行数
     */
    int updateById(LineProcessRoute item);

    /**
     * 根据主键删除线路工艺路线。
     *
     * @param id 主键ID
     * @return 影响行数
     */
    int deleteById(@Param("id") Long id);
}
