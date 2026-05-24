package com.example.tobacco.schedule.model;

import com.example.tobacco.entity.Cabinet;
import com.example.tobacco.entity.CabinetGroup;

import java.time.LocalDateTime;

/**
 * 柜位试排后的时间结果。
 */
public class CabinetUsagePlan {
    /** 柜组。 */
    public CabinetGroup group;
    /** 具体柜位。 */
    public Cabinet cabinet;
    /** 入柜开始时间。 */
    public LocalDateTime inStart;
    /** 入柜完成时间。 */
    public LocalDateTime inEnd;
    /** 最小允许出柜/供丝时间。 */
    public LocalDateTime minOutStart;
    /** 标准出柜/供丝时间。 */
    public LocalDateTime standardOutStart;
    /** 最晚允许出柜/供丝时间。 */
    public LocalDateTime maxOutStart;
    /** 实际出柜/供丝开始时间。 */
    public LocalDateTime outStart;
    /** 实际出柜/供丝完成时间。 */
    public LocalDateTime outEnd;
    /** 柜位释放时间；need_cleaning=0 时等于出柜/供丝完成时间。 */
    public LocalDateTime releaseEnd;
    /** 入柜持续分钟。 */
    public int inDurationMin;
    /** 停留持续分钟。 */
    public int stayDurationMin;
    /** 出柜或供丝持续分钟。 */
    public int outDurationMin;
    /** 清柜持续分钟。 */
    public int clearDurationMin;
    /** 是否贮丝柜供丝。 */
    public boolean feedMode;
    /** 贮丝柜对应的具体喂丝机资源Key，普通柜为空。 */
    public String feederResourceKey;
}
