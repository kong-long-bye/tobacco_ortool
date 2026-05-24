package com.example.tobacco.schedule.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * OR-Tools 求解输出模型。
 */
public class ScheduleSolution {
    public boolean success;
    public String solverStatus;
    public double objectiveValue;
    public long solveTimeMillis;
    public LocalDateTime planStartTime;
    public LocalDateTime planEndTime;
    public int makespanMinutes;
    public List<Long> finalBatchOrder = new ArrayList<>();
    public List<ScheduledOperation> operations = new ArrayList<>();
    public List<CabinetOccupancySlot> cabinetOccupancies = new ArrayList<>();
    public List<String> diagnostics = new ArrayList<>();

    public static ScheduleSolution fail(String status, List<String> diagnostics, long solveTimeMillis) {
        ScheduleSolution solution = new ScheduleSolution();
        solution.success = false;
        solution.solverStatus = status;
        solution.solveTimeMillis = solveTimeMillis;
        if (diagnostics != null) {
            solution.diagnostics.addAll(diagnostics);
        }
        return solution;
    }

    /**
     * 柜位占用解码结果。
     */
    public static class CabinetOccupancySlot {
        public Long batchId;
        public String batchNo;
        public String occupancyKey;
        public String cabinetRole;
        public Long cabinetTypeId;
        public Long cabinetGroupId;
        public String cabinetGroupCode;
        public Long cabinetId;
        public String cabinetCode;
        public int inStartMinute;
        public int inFinishMinute;
        public int minOutMinute;
        public int standardOutMinute;
        public int maxOutMinute;
        public int outStartMinute;
        public int outFinishMinute;
        public int releaseMinute;
        public boolean allowEarlyOut;
        public boolean directionLockEnabled;
        public boolean groupAllowMultiBatch;
    }
}
