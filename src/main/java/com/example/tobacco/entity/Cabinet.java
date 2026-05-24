package com.example.tobacco.entity;

import java.time.LocalDateTime;

/**
 * 单个柜位实体，对应 cabinet 表。
 */
public class Cabinet {
    /** 主键ID。 */
    public Long id;
    /** 所属柜组ID。 */
    public Long cabinetGroupId;
    /** 柜位编码，例如 柜组编码.序号。 */
    public String cabinetCode;
    /** 柜位名称，例如 YH1（A/B）。 */
    public String cabinetName;
    /** 柜位顺序。 */
    public Integer seqNo;
    /** 是否启用：1启用，0停用。 */
    public Integer enabled;
    /** 创建时间。 */
    public LocalDateTime createdAt;
    /** 更新时间。 */
    public LocalDateTime updatedAt;
}
