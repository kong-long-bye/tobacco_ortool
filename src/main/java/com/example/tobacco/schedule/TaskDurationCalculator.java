package com.example.tobacco.schedule;

import java.math.BigDecimal;
import java.math.RoundingMode;

import org.springframework.stereotype.Service;

/**
 * 任务时长计算器。
 */
@Service
public class TaskDurationCalculator {

    /**
     * 计算普通工序时长：ceil(数量kg / 能力kg/h * 60)。
     *
     * @param quantityKg 批次数量kg
     * @param capacityKgPerHour 处理能力kg/h
     * @return 持续分钟
     */
    public int processDuration(BigDecimal quantityKg, BigDecimal capacityKgPerHour) {
        if (capacityKgPerHour == null || capacityKgPerHour.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("普通工序生产能力未配置或小于等于0");
        }
        return quantityKg.multiply(BigDecimal.valueOf(60)).divide(capacityKgPerHour, 0, RoundingMode.CEILING).intValue();
    }

    /**
     * 计算按 kg/min 速度处理的时长：ceil(数量kg / 速度kg/min)。
     *
     * @param quantityKg 批次数量kg
     * @param speedKgMin 速度kg/min
     * @return 持续分钟
     */
    public int minuteSpeedDuration(BigDecimal quantityKg, BigDecimal speedKgMin) {
        if (speedKgMin == null || speedKgMin.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("柜位或喂丝机速度未配置或小于等于0");
        }
        return quantityKg.divide(speedKgMin, 0, RoundingMode.CEILING).intValue();
    }
}
