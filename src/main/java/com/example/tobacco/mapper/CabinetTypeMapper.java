package com.example.tobacco.mapper;

import com.example.tobacco.entity.CabinetType;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 柜位类型 Mapper。
 */
@Mapper
public interface CabinetTypeMapper {

    /**
     * 查询柜位类型列表。
     *
     * @param keyword 类型编码或名称关键词，可为空
     * @return 柜位类型列表
     */
    List<CabinetType> selectList(@Param("keyword") String keyword);

    /**
     * 根据主键查询柜位类型。
     *
     * @param id 主键ID
     * @return 柜位类型
     */
    CabinetType selectById(@Param("id") Long id);

    /**
     * 新增柜位类型。
     *
     * @param item 柜位类型
     * @return 影响行数
     */
    int insert(CabinetType item);

    /**
     * 根据主键更新柜位类型。
     *
     * @param item 柜位类型
     * @return 影响行数
     */
    int updateById(CabinetType item);

    /**
     * 根据主键删除柜位类型。
     *
     * @param id 主键ID
     * @return 影响行数
     */
    int deleteById(@Param("id") Long id);
}
