package com.example.tobacco.mapper;

import com.example.tobacco.entity.CabinetGroup;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 柜组配置 Mapper。
 */
@Mapper
public interface CabinetGroupMapper {

    /**
     * 查询柜组配置列表。
     *
     * @param cabinetTypeId 柜位类型ID，可为空
     * @param keyword 柜组编码关键词，可为空
     * @return 柜组配置列表
     */
    List<CabinetGroup> selectList(@Param("cabinetTypeId") Long cabinetTypeId, @Param("keyword") String keyword);

    /**
     * 根据主键查询柜组配置。
     *
     * @param id 主键ID
     * @return 柜组配置
     */
    CabinetGroup selectById(@Param("id") Long id);

    /**
     * 新增柜组配置。
     *
     * @param item 柜组配置
     * @return 影响行数
     */
    int insert(CabinetGroup item);

    /**
     * 根据主键更新柜组配置。
     *
     * @param item 柜组配置
     * @return 影响行数
     */
    int updateById(CabinetGroup item);

    /**
     * 根据主键删除柜组配置。
     *
     * @param id 主键ID
     * @return 影响行数
     */
    int deleteById(@Param("id") Long id);
}
