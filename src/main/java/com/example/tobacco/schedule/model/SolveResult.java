package com.example.tobacco.schedule.model;

import com.example.tobacco.entity.CabinetOccupancy;
import com.example.tobacco.entity.ScheduleTask;
import com.example.tobacco.schedule.CabinetGroupLockManager;
import com.example.tobacco.schedule.ResourceTimeline;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 一条候选路线的试排结果。
 */
public class SolveResult {
    /** 是否成功。 */
    public boolean success;
    /** 失败原因。 */
    public String message;
    /** 该路线生成的任务。 */
    public List<ScheduleTask> tasks = new ArrayList<>();
    /** 该路线生成的柜位占用。 */
    public List<CabinetOccupancy> occupancies = new ArrayList<>();
    /** 试排后的资源时间轴。 */
    public ResourceTimeline timeline;
    /** 试排后的方向锁状态。 */
    public CabinetGroupLockManager lockManager;
    /** 批次完成时间。 */
    public LocalDateTime endTime;

    /**
     * 创建失败结果。
     *
     * @param message 失败原因
     * @return 失败结果
     */
    public static SolveResult fail(String message) {
        SolveResult result = new SolveResult();
        result.success = false;
        result.message = message;
        return result;
    }
}
