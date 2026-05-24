package com.example.tobacco.entity;

/**
 * 批次-柜子限制实体，对应 batch_cabinet_rule 表。
 */
public class BatchCabinetRule {
    /** 主键ID。 */
    public Long id;
    /** 批次ID。 */
    public Long batchId;
    /** 柜位类型ID。 */
    public Long cabinetTypeId;
    /** 是否需要该类柜：1是，0否。 */
    public Integer required;
    /** 最小停留时间 min。 */
    public Integer minStayMin;
    /** 标准停留时间 min。 */
    public Integer standardStayMin;
    /** 最大停留时间 min。 */
    public Integer maxStayMin;
    /** 是否允许提前出柜：1是，0否。 */
    public Integer allowEarlyOut;
    /** 时间计算起点。 */
    public String timeStartPoint;
    /** 时间计算终点。 */
    public String timeEndPoint;
}
