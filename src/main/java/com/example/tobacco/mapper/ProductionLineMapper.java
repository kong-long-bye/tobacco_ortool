package com.example.tobacco.mapper;

import com.example.tobacco.entity.ProductionLine;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 生产线 Mapper。
 */
@Mapper
public interface ProductionLineMapper {

    /**
     * 根据关键词查询生产线列表。
     *
     * @param keyword 线路编码或名称关键词
     * @return 生产线列表
     */
    List<ProductionLine> selectList(@Param("keyword") String keyword);

    /**
     * 根据主键查询生产线。
     *
     * @param id 主键ID
     * @return 生产线信息
     */
    ProductionLine selectById(@Param("id") Long id);

    /**
     * 新增生产线。
     *
     * @param item 生产线信息
     * @return 影响行数
     */
    int insert(ProductionLine item);

    /**
     * 根据主键更新生产线。
     *
     * @param item 生产线信息
     * @return 影响行数
     */
    int updateById(ProductionLine item);

    /**
     * 根据主键删除生产线。
     *
     * @param id 主键ID
     * @return 影响行数
     */
    int deleteById(@Param("id") Long id);
}
