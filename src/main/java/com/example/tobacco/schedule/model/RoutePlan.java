package com.example.tobacco.schedule.model;

import java.util.ArrayList;
import java.util.List;

/**
 * 一个批次的一条完整候选方案。这里的候选方案已经展开到具体线路、柜组、柜位组合。
 */
public class RoutePlan {
    /** 候选路线索引，按确定性排序后生成。 */
    public int routeIndex;
    /** 人类可读路线名。 */
    public String routeName;

    public Long frontLineId;
    public String frontLineCode;
    public Long middleLineId;
    public String middleLineCode;
    public Long rearLineId;
    public String rearLineCode;

    /** 该路线内全部任务定义，按工艺顺序排列。 */
    public List<OperationDef> operations = new ArrayList<>();
    /** 该路线内全部柜位占用定义。 */
    public List<CabinetUse> cabinetUses = new ArrayList<>();

    /** 跨线惩罚。 */
    public int crossLinePenalty;
    /** 稳定 tie-breaker 惩罚，权重很小，只用于同分解稳定输出。 */
    public int tieBreakerPenalty;

    public int totalMaxDuration() {
        int total = 0;
        for (OperationDef op : operations) {
            total += op.maxDurationForModel();
        }
        return total;
    }

    public int totalMinDuration() {
        int total = 0;
        for (OperationDef op : operations) {
            total += op.minDurationForModel();
        }
        return total;
    }

    /**
     * 一次柜位占用，从入柜开始到释放结束；need_cleaning=0 时释放点为出柜/喂丝完成。
     */
    public static class CabinetUse {
        public String occupancyKey;
        public String cabinetRole;
        public Long cabinetTypeId;
        public Long cabinetGroupId;
        public String cabinetGroupCode;
        public Long cabinetId;
        public String cabinetCode;
        public Long inputLineId;
        public String inputLineCode;
        public Long outputLineId;
        public String outputLineCode;
        public boolean feederMode;
        public boolean groupAllowMultiBatch;
        public boolean directionLockEnabled;

        public int minStayMin;
        public int standardStayMin;
        public int maxStayMin;
        public boolean allowEarlyOut;

        public OperationDef inOperation;
        public OperationDef stayOperation;
        public OperationDef outOrFeedOperation;
        public OperationDef clearOperation;
    }
}
