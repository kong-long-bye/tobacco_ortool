package com.example.tobacco.mapper;

import com.example.tobacco.entity.SchedulePlan;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 排班方案 Mapper。
 */
@Mapper
public interface SchedulePlanMapper {
    int insert(SchedulePlan item);
    List<SchedulePlan> selectList();
    SchedulePlan selectById(@Param("id") Long id);
    SchedulePlan selectByIdForUpdate(@Param("id") Long id);
    int updateStatus(@Param("id") Long id, @Param("status") String status);
    int updateGeneratedResult(SchedulePlan item);
    int deleteById(@Param("id") Long id);
}
