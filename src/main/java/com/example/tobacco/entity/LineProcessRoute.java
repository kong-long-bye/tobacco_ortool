package com.example.tobacco.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 线路工艺路线实体，对应 line_process_route 表。
 */
public class LineProcessRoute {
    /** 主键ID。 */
    public Long id;
    /** 线路ID。 */
    public Long lineId;
    /** 工序顺序。 */
    public Integer seqNo;
    /** 工序ID。 */
    public Long stepId;
    /** 如果该节点是柜位，则关联柜位类型ID。 */
    public Long cabinetTypeId;
    /** 生产能力 kg/h。 */
    public BigDecimal capacityKgPerHour;
    /** 生产能力描述。 */
    public String capacityDesc;
    /** 是否启用：1启用，0停用。 */
    public Integer enabled;
    /** 创建时间。 */
    public LocalDateTime createdAt;
    /** 更新时间。 */
    public LocalDateTime updatedAt;
}
