package com.example.tobacco.mapper;

import com.example.tobacco.entity.ProductionBatch;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 批次 Mapper。
 */
@Mapper
public interface ProductionBatchMapper {

    /**
     * 根据关键词查询批次列表。
     *
     * @param keyword 批次号或牌号关键词
     * @return 批次列表
     */
    List<ProductionBatch> selectList(@Param("keyword") String keyword);

    /**
     * 根据主键查询批次。
     *
     * @param id 主键ID
     * @return 批次信息
     */
    ProductionBatch selectById(@Param("id") Long id);

    /**
     * 新增批次。
     *
     * @param item 批次信息
     * @return 影响行数
     */
    int insert(ProductionBatch item);

    /**
     * 根据主键更新批次。
     *
     * @param item 批次信息
     * @return 影响行数
     */
    int updateById(ProductionBatch item);

    /**
     * 根据主键删除批次。
     *
     * @param id 主键ID
     * @return 影响行数
     */
    int deleteById(@Param("id") Long id);
}
