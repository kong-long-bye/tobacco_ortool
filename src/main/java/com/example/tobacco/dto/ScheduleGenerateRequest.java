package com.example.tobacco.dto;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 排班计划生成请求 DTO。
 */
public class ScheduleGenerateRequest {
    /** 排班计划名称。 */
    public String planName;

    /** 计划开始时间，支持 yyyy-MM-dd HH:mm:ss。 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    public LocalDateTime planStartTime;

    /** 指定排班批次ID列表；为空时默认读取 NEW 状态批次。 */
    public List<Long> batchIds;
}
