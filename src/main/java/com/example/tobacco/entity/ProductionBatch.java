package com.example.tobacco.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 批次实体，对应 production_batch 表。
 */
public class ProductionBatch {
    /** 主键ID。 */
    public Long id;
    /** 批次号。 */
    public String batchNo;
    /** 批次数量 kg。 */
    public BigDecimal quantityKg;
    /** 牌号。 */
    public String brandName;
    /** 线路模式：A_ONLY、B_ONLY、AB_ALLOWED、CUSTOM。 */
    public String routeMode;
    /** 批次状态：NEW、SCHEDULING、SCHEDULED、FINISHED。 */
    public String status;
    /** 备注。 */
    public String remark;
    /** 创建时间。 */
    public LocalDateTime createdAt;
    /** 更新时间。 */
    public LocalDateTime updatedAt;
}
