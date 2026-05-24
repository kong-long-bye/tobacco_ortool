package com.example.tobacco.entity;

/**
 * 柜组可进入线路实体，对应 cabinet_group_entry_line 表。
 */
public class CabinetGroupEntryLine {
    /** 主键ID。 */
    public Long id;
    /** 柜组ID。 */
    public Long cabinetGroupId;
    /** 可进入线路ID。 */
    public Long lineId;
}
