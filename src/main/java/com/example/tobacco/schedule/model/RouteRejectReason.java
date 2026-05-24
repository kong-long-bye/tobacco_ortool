package com.example.tobacco.schedule.model;

/**
 * 候选路线展开时被过滤/拒绝的具体原因。
 *
 * <p>用于排查“为什么某个柜组/柜位没有进入 OR-Tools 候选路线”。</p>
 */
public class RouteRejectReason {
    public String batchNo;
    public String stage;
    public String candidateName;

    public String premixGroupCode;
    public String premixCabinetCode;
    public String leafGroupCode;
    public String leafCabinetCode;
    public String silkGroupCode;
    public String silkCabinetCode;

    public String reason;

    public RouteRejectReason() {
    }

    public RouteRejectReason(String batchNo,
                             String stage,
                             String candidateName,
                             String premixGroupCode,
                             String premixCabinetCode,
                             String leafGroupCode,
                             String leafCabinetCode,
                             String silkGroupCode,
                             String silkCabinetCode,
                             String reason) {
        this.batchNo = batchNo;
        this.stage = stage;
        this.candidateName = candidateName;
        this.premixGroupCode = premixGroupCode;
        this.premixCabinetCode = premixCabinetCode;
        this.leafGroupCode = leafGroupCode;
        this.leafCabinetCode = leafCabinetCode;
        this.silkGroupCode = silkGroupCode;
        this.silkCabinetCode = silkCabinetCode;
        this.reason = reason;
    }

    @Override
    public String toString() {
        return "批次" + safe(batchNo)
                + " 阶段=" + safe(stage)
                + " 候选=" + safe(candidateName)
                + " 预混=" + safe(premixGroupCode) + "/" + safe(premixCabinetCode)
                + " 储叶=" + safe(leafGroupCode) + "/" + safe(leafCabinetCode)
                + " 贮丝=" + safe(silkGroupCode) + "/" + safe(silkCabinetCode)
                + " 原因=" + safe(reason);
    }

    private String safe(String value) {
        return value == null || value.isBlank() ? "-" : value;
    }
}
