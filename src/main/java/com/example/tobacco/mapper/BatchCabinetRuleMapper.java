package com.example.tobacco.mapper;

import com.example.tobacco.entity.BatchCabinetRule;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 批次-柜子限制 Mapper。
 */
@Mapper
public interface BatchCabinetRuleMapper {

    /**
     * 查询批次-柜子限制列表。
     *
     * @param batchId 批次ID，可为空
     * @param cabinetTypeId 柜位类型ID，可为空
     * @return 批次-柜子限制列表
     */
    List<BatchCabinetRule> selectList(@Param("batchId") Long batchId, @Param("cabinetTypeId") Long cabinetTypeId);

    /**
     * 根据主键查询批次-柜子限制。
     *
     * @param id 主键ID
     * @return 批次-柜子限制
     */
    BatchCabinetRule selectById(@Param("id") Long id);

    /**
     * 新增批次-柜子限制。
     *
     * @param item 批次-柜子限制
     * @return 影响行数
     */
    int insert(BatchCabinetRule item);

    /**
     * 根据主键更新批次-柜子限制。
     *
     * @param item 批次-柜子限制
     * @return 影响行数
     */
    int updateById(BatchCabinetRule item);

    /**
     * 根据主键删除批次-柜子限制。
     *
     * @param id 主键ID
     * @return 影响行数
     */
    int deleteById(@Param("id") Long id);
}
