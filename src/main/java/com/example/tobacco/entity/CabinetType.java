package com.example.tobacco.entity;

import java.time.LocalDateTime;

/**
 * 柜位类型实体，对应 cabinet_type 表。
 */
public class CabinetType {
    /** 主键ID。 */
    public Long id;
    /** 柜位类型编码。 */
    public String typeCode;
    /** 柜位类型名称。 */
    public String typeName;
    /** 前置工序ID。 */
    public Long predecessorStepId;
    /** 后续工序或资源ID。 */
    public Long successorStepId;
    /** 备注。 */
    public String remark;
    /** 创建时间。 */
    public LocalDateTime createdAt;
    /** 更新时间。 */
    public LocalDateTime updatedAt;
}
