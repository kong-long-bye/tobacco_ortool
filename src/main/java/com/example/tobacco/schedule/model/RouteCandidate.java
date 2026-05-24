package com.example.tobacco.schedule.model;

import com.example.tobacco.entity.CabinetGroup;

import java.util.ArrayList;
import java.util.List;

/**
 * 单个批次的一条候选混线路由。
 * 预混柜因固定出线会影响中段线路，仍在候选路线中确定；
 * 储叶柜和贮丝柜保留为柜组候选集合，由 CabinetAllocator 对全部柜组/柜位完整试排并选择最早完成方案。
 */
public class RouteCandidate {
    /** 前段线路编码。 */
    public String frontLineCode;
    /** 前段线路ID。 */
    public Long frontLineId;
    /** 预混柜类型编码，来自数据库 cabinet_type。 */
    public String premixTypeCode;
    /** 预混柜组。 */
    public CabinetGroup premixGroup;
    /** 中段线路编码，由预混柜固定出线或允许出线配置决定。 */
    public String middleLineCode;
    /** 中段线路ID。 */
    public Long middleLineId;
    /** 储叶柜类型编码，来自数据库 cabinet_type。 */
    public String leafStorageTypeCode;
    /** 兼容字段：最终由分配器选择的储叶柜组。 */
    public CabinetGroup leafStorageGroup;
    /** 储叶柜候选柜组集合。 */
    public List<CabinetGroup> leafStorageGroups = new ArrayList<>();
    /** 后段线路编码，由储叶柜出线决定。 */
    public String rearLineCode;
    /** 后段线路ID。 */
    public Long rearLineId;
    /** 贮丝柜类型编码，来自数据库 cabinet_type。 */
    public String silkStorageTypeCode;
    /** 兼容字段：最终由分配器选择的贮丝柜组。 */
    public CabinetGroup silkStorageGroup;
    /** 贮丝柜候选柜组集合。 */
    public List<CabinetGroup> silkStorageGroups = new ArrayList<>();
    /** 便于排错的人类可读路线名。 */
    public String routeName;
}
