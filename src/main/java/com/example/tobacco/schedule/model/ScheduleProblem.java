package com.example.tobacco.schedule.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * OR-Tools CP-SAT 输入模型。所有时间均为相对 planStartTime 的分钟。
 */
public class ScheduleProblem {
    public String planName;
    public LocalDateTime planStartTime;
    public int horizonMinutes;
    public List<BatchJob> batchJobs = new ArrayList<>();
    public List<String> diagnostics = new ArrayList<>();
}
