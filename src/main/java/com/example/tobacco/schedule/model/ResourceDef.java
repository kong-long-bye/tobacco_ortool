package com.example.tobacco.schedule.model;

/**
 * OR-Tools 排产模型中的资源定义。
 */
public class ResourceDef {
    /** 资源唯一Key，例如 PROCESS:A:切片、CABINET:1129.1、CABINET_GROUP:1222。 */
    public String resourceKey;
    /** 资源类型：PROCESS、CABINET、CABINET_GROUP、FEEDER、DIRECTION_LOCK。 */
    public String resourceType;
    /** 资源业务ID，可为空。 */
    public Long resourceId;
    /** 资源编码，可为空。 */
    public String resourceCode;

    public ResourceDef() {
    }

    public ResourceDef(String resourceKey, String resourceType, Long resourceId, String resourceCode) {
        this.resourceKey = resourceKey;
        this.resourceType = resourceType;
        this.resourceId = resourceId;
        this.resourceCode = resourceCode;
    }
}
