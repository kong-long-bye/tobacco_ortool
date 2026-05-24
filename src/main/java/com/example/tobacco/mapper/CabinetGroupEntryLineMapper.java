package com.example.tobacco.mapper;

import com.example.tobacco.entity.CabinetGroupEntryLine;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 柜组可进入线路 Mapper。
 */
@Mapper
public interface CabinetGroupEntryLineMapper {

    /**
     * 查询柜组可进入线路列表。
     *
     * @param cabinetGroupId 柜组ID，可为空
     * @return 柜组可进入线路列表
     */
    List<CabinetGroupEntryLine> selectList(@Param("cabinetGroupId") Long cabinetGroupId);

    /**
     * 根据主键查询柜组可进入线路。
     *
     * @param id 主键ID
     * @return 柜组可进入线路
     */
    CabinetGroupEntryLine selectById(@Param("id") Long id);

    /**
     * 新增柜组可进入线路。
     *
     * @param item 柜组可进入线路
     * @return 影响行数
     */
    int insert(CabinetGroupEntryLine item);

    /**
     * 根据主键更新柜组可进入线路。
     *
     * @param item 柜组可进入线路
     * @return 影响行数
     */
    int updateById(CabinetGroupEntryLine item);

    /**
     * 根据主键删除柜组可进入线路。
     *
     * @param id 主键ID
     * @return 影响行数
     */
    int deleteById(@Param("id") Long id);
}
