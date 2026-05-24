package com.example.tobacco.mapper;

import com.example.tobacco.entity.Cabinet;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 单个柜位 Mapper。
 */
@Mapper
public interface CabinetMapper {

    /**
     * 查询柜位列表。
     *
     * @param cabinetGroupId 柜组ID，可为空
     * @param keyword 柜位编码或名称关键词，可为空
     * @return 柜位列表
     */
    List<Cabinet> selectList(@Param("cabinetGroupId") Long cabinetGroupId, @Param("keyword") String keyword);

    /**
     * 根据主键查询柜位。
     *
     * @param id 主键ID
     * @return 柜位信息
     */
    Cabinet selectById(@Param("id") Long id);

    /**
     * 新增柜位。
     *
     * @param item 柜位信息
     * @return 影响行数
     */
    int insert(Cabinet item);

    /**
     * 根据主键更新柜位。
     *
     * @param item 柜位信息
     * @return 影响行数
     */
    int updateById(Cabinet item);

    /**
     * 根据主键删除柜位。
     *
     * @param id 主键ID
     * @return 影响行数
     */
    int deleteById(@Param("id") Long id);
}
