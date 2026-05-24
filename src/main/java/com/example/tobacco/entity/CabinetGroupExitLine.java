package com.example.tobacco.entity;

/**
 * 柜组可出线路实体，对应 cabinet_group_exit_line 表。
 */
public class CabinetGroupExitLine {
    /** 主键ID。 */
    public Long id;
    /** 柜组ID。 */
    public Long cabinetGroupId;
    /** 可出线路ID。 */
    public Long lineId;
}
