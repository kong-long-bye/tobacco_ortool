package com.example.tobacco.entity;

import java.time.LocalDateTime;

/**
 * 生产线实体，对应 production_line 表。
 */
public class ProductionLine {
    /** 主键ID。 */
    public Long id;
    /** 线路编码，例如 A、B。 */
    public String lineCode;
    /** 线路名称，例如 A线、B线。 */
    public String lineName;
    /** 是否启用：1启用，0停用。 */
    public Integer enabled;
    /** 创建时间。 */
    public LocalDateTime createdAt;
    /** 更新时间。 */
    public LocalDateTime updatedAt;
}
