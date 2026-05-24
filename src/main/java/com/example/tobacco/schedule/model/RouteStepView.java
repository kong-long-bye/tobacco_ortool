package com.example.tobacco.schedule.model;

import java.math.BigDecimal;

/**
 * 带线路和工序名称的工艺路线视图，用于排班算法读取工序链。
 */
public class RouteStepView {
    /** 线路工艺路线ID。 */
    public Long routeId;
    /** 线路ID。 */
    public Long lineId;
    /** 线路编码，例如 A、B。 */
    public String lineCode;
    /** 线路名称。 */
    public String lineName;
    /** 工序顺序。 */
    public Integer seqNo;
    /** 工序ID。 */
    public Long stepId;
    /** 工序编码。 */
    public String stepCode;
    /** 工序名称。 */
    public String stepName;
    /** 工序类型：OPERATION、CABINET、RESOURCE。 */
    public String stepType;
    /** 柜位类型ID，非柜位节点为空。 */
    public Long cabinetTypeId;
    /** 柜位类型编码，例如 PREMIX、LEAF_STORAGE、SILK_STORAGE。 */
    public String cabinetTypeCode;
    /** 柜位类型名称。 */
    public String cabinetTypeName;
    /** 普通工序生产能力 kg/h。 */
    public BigDecimal capacityKgPerHour;
}
