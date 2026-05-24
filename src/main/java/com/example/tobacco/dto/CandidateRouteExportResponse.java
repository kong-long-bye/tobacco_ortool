package com.example.tobacco.dto;

import java.util.ArrayList;
import java.util.List;

/**
 * 候选线路导出结果。
 */
public class CandidateRouteExportResponse {
    /** 导出的CSV文件名。 */
    public String fileName;

    /** 服务器本地文件路径。 */
    public String filePath;

    /** 可直接下载CSV的接口地址。 */
    public String downloadUrl;

    /** 批次数量。 */
    public int batchCount;

    /** 完整候选线路总数，已经展开到具体柜位。 */
    public int routePlanCount;

    /** 被过滤/拒绝的候选项原因总数。 */
    public int rejectReasonCount;

    /** 每个批次的候选线路摘要。 */
    public List<BatchCandidateSummary> batchSummaries = new ArrayList<>();

    /** 诊断提示。 */
    public List<String> diagnostics = new ArrayList<>();

    public static class BatchCandidateSummary {
        public Long batchId;
        public String batchNo;
        public String routeMode;
        public int rawCandidateCount;
        public int routePlanCount;
        public int rejectReasonCount;
        public List<String> sampleRoutes = new ArrayList<>();
        public List<String> sampleRejectReasons = new ArrayList<>();
    }
}
