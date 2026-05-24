package com.example.tobacco.schedule.model;

import com.example.tobacco.entity.Cabinet;
import com.example.tobacco.entity.CabinetGroup;
import com.example.tobacco.entity.CabinetType;
import com.example.tobacco.entity.ProductionLine;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 排班配置快照，避免算法过程中反复查询数据库。
 */
public class ScheduleConfig {
    /** 线路ID到线路。 */
    public final Map<Long, ProductionLine> lineById = new HashMap<>();
    /** 线路编码到线路。 */
    public final Map<String, ProductionLine> lineByCode = new HashMap<>();
    /** 柜位类型ID到柜位类型。 */
    public final Map<Long, CabinetType> cabinetTypeById = new HashMap<>();
    /** 柜位类型编码到柜位类型。 */
    public final Map<String, CabinetType> cabinetTypeByCode = new HashMap<>();
    /** 柜组ID到柜组。 */
    public final Map<Long, CabinetGroup> groupById = new HashMap<>();
    /** 柜位ID到柜位。 */
    public final Map<Long, Cabinet> cabinetById = new HashMap<>();
    /** 柜位类型编码到柜组列表。 */
    public final Map<String, List<CabinetGroup>> groupsByTypeCode = new HashMap<>();
    /** 柜组ID到柜位列表。 */
    public final Map<Long, List<Cabinet>> cabinetsByGroupId = new HashMap<>();
    /** 柜组ID到允许进入线路ID集合。 */
    public final Map<Long, Set<Long>> entryLineIdsByGroupId = new HashMap<>();
    /** 柜组ID到允许出线路ID集合。 */
    public final Map<Long, Set<Long>> exitLineIdsByGroupId = new HashMap<>();
    /** 线路编码到工艺路线步骤。 */
    public final Map<String, List<RouteStepView>> routeStepsByLineCode = new HashMap<>();

    /**
     * 判断柜组是否允许指定线路进入。
     *
     * @param groupId 柜组ID
     * @param lineId 线路ID
     * @return 是否允许进入
     */
    public boolean canEnter(Long groupId, Long lineId) {
        return groupId != null && lineId != null
                && entryLineIdsByGroupId.getOrDefault(groupId, new HashSet<>()).contains(lineId);
    }

    /**
     * 判断柜组是否允许指定线路出线。
     *
     * @param groupId 柜组ID
     * @param lineId 线路ID
     * @return 是否允许出线
     */
    public boolean canExit(Long groupId, Long lineId) {
        return groupId != null && lineId != null
                && exitLineIdsByGroupId.getOrDefault(groupId, new HashSet<>()).contains(lineId);
    }

    /**
     * 获取柜组下启用柜位列表。
     *
     * @param groupId 柜组ID
     * @return 柜位列表
     */
    public List<Cabinet> cabinetsOf(Long groupId) {
        return cabinetsByGroupId.getOrDefault(groupId, new ArrayList<>());
    }

    /**
     * 根据排班角色解析数据库中的实际柜位类型编码。
     * 优先使用数据库 type_code 的通用编码；如果现场库改成中文或其他编码，则退回按 type_name/type_code 语义识别。
     * 这里不依赖任何柜组编码。
     *
     * @param role 排班角色：PREMIX、LEAF_STORAGE、SILK_STORAGE
     * @return 实际柜位类型编码；找不到返回 null
     */
    public String resolveCabinetTypeCode(String role) {
        if (role == null) {
            return null;
        }
        if (cabinetTypeByCode.containsKey(role)) {
            return role;
        }
        for (CabinetType type : cabinetTypeById.values()) {
            String code = normalize(type.typeCode);
            String name = normalize(type.typeName);
            if (matchesRole(role, code) || matchesRole(role, name)) {
                return type.typeCode;
            }
        }
        return null;
    }

    /**
     * 按排班角色读取启用柜组。
     *
     * @param role 排班角色
     * @return 柜组列表
     */
    public List<CabinetGroup> groupsByRole(String role) {
        String typeCode = resolveCabinetTypeCode(role);
        if (typeCode == null) {
            return new ArrayList<>();
        }
        return groupsByTypeCode.getOrDefault(typeCode, new ArrayList<>());
    }

    /**
     * 根据柜组读取类型编码。
     *
     * @param group 柜组
     * @return 类型编码
     */
    public String typeCodeOf(CabinetGroup group) {
        if (group == null) {
            return null;
        }
        CabinetType type = cabinetTypeById.get(group.cabinetTypeId);
        return type == null ? null : type.typeCode;
    }

    /**
     * 是否允许同一柜组同时存在多个批次。
     *
     * @param group 柜组
     * @return true 表示同组不同柜位可同时占用不同批次
     */
    public boolean allowMultiBatchInGroup(CabinetGroup group) {
        return group != null && group.allowMultiBatchInGroup != null && group.allowMultiBatchInGroup == 1;
    }

    /**
     * 柜组是否启用方向锁。
     *
     * @param group 柜组
     * @return true 表示该柜组参与方向锁
     */
    public boolean directionLockEnabled(CabinetGroup group) {
        return group != null
                && group.directionLockEnabled != null
                && group.directionLockEnabled == 1
                && "OUT_START".equalsIgnoreCase(group.directionLockTrigger == null ? "" : group.directionLockTrigger);
    }

    private boolean matchesRole(String role, String value) {
        if (value == null || value.isEmpty()) {
            return false;
        }
        if ("PREMIX".equals(role)) {
            return value.contains("PREMIX") || value.contains("PRE_MIX") || value.contains("预混");
        }
        if ("LEAF_STORAGE".equals(role)) {
            return value.contains("LEAF") || value.contains("储叶") || value.contains("貯葉") || value.contains("贮叶");
        }
        if ("SILK_STORAGE".equals(role)) {
            return value.contains("SILK") || value.contains("储丝") || value.contains("贮丝") || value.contains("貯絲");
        }
        return value.contains(role);
    }

    private String normalize(String value) {
        if (value == null) {
            return null;
        }
        return value.trim().toUpperCase(Locale.ROOT);
    }
}
