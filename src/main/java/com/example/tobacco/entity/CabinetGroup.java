package com.example.tobacco.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 柜组配置实体，对应 cabinet_group 表。
 */
public class CabinetGroup {
    /** 主键ID。 */
    public Long id;
    /** 柜组编码，来自数据库配置。 */
    public String groupCode;
    /** 柜位类型ID。 */
    public Long cabinetTypeId;
    /** 固定出线ID，没有固定出线则为空。 */
    public Long fixedOutputLineId;
    /** 单柜容量 kg。 */
    public BigDecimal capacityKg;
    /** 是否单柜单批：1是，0否。 */
    public Integer singleBatchPerCabinet;
    /** 是否允许多柜拆分：1是，0否。 */
    public Integer allowSplit;
    /** 是否允许同一组多个批次：1是，0否。 */
    public Integer allowMultiBatchInGroup;
    /** 是否参与组方向锁定：1是，0否。 */
    public Integer directionLockEnabled;
    /** 方向锁定触发点：NONE、OUT_START。 */
    public String directionLockTrigger;
    /** 方向解锁条件：NONE、BATCH_FINISHED、GROUP_EMPTY。 */
    public String directionUnlockCondition;
    /** 入柜速度 kg/min。 */
    public BigDecimal inSpeedKgMin;
    /** 出柜速度 kg/min。 */
    public BigDecimal outSpeedKgMin;
    /** 喂丝机处理速度 kg/min，仅贮丝柜使用。 */
    public BigDecimal feederSpeedKgMin;
    /** 清柜时间 min。 */
    public Integer clearTimeMin;
    /** 是否需要清洗/换牌清理：1是，0否。 */
    public Integer needCleaning;
    /** 是否可供给喂丝机：1是，0否。 */
    public Integer canSupplyFeeder;
    /** 是否启用：1启用，0停用。 */
    public Integer enabled;
    /** 备注。 */
    public String remark;
    /** 创建时间。 */
    public LocalDateTime createdAt;
    /** 更新时间。 */
    public LocalDateTime updatedAt;
}
