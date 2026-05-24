package com.example.tobacco.schedule.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * A/B 线路和柜子交汇点组成的路线图。
 */
public class RouteGraph {
    /** 线路编码到工艺步骤列表。 */
    private final Map<String, List<RouteStepView>> stepsByLineCode;

    /**
     * 构造路线图。
     *
     * @param stepsByLineCode 线路步骤映射
     */
    public RouteGraph(Map<String, List<RouteStepView>> stepsByLineCode) {
        this.stepsByLineCode = stepsByLineCode;
    }

    /**
     * 读取某条线路上某个柜位节点之前的普通工序。
     *
     * @param lineCode 线路编码
     * @param cabinetTypeCode 柜位类型编码
     * @return 普通工序列表
     */
    public List<RouteStepView> normalStepsBefore(String lineCode, String cabinetTypeCode) {
        List<RouteStepView> result = new ArrayList<>();
        for (RouteStepView step : stepsByLineCode.getOrDefault(lineCode, new ArrayList<>())) {
            if (cabinetTypeCode.equals(step.cabinetTypeCode)) {
                break;
            }
            if ("OPERATION".equals(step.stepType)) {
                result.add(step);
            }
        }
        return result;
    }

    /**
     * 读取两个柜位节点之间的普通工序。
     *
     * @param lineCode 线路编码
     * @param startCabinetTypeCode 起始柜位类型编码
     * @param endCabinetTypeCode 结束柜位类型编码
     * @return 普通工序列表
     */
    public List<RouteStepView> normalStepsBetween(String lineCode, String startCabinetTypeCode, String endCabinetTypeCode) {
        List<RouteStepView> result = new ArrayList<>();
        boolean started = false;
        for (RouteStepView step : stepsByLineCode.getOrDefault(lineCode, new ArrayList<>())) {
            if (startCabinetTypeCode.equals(step.cabinetTypeCode)) {
                started = true;
                continue;
            }
            if (endCabinetTypeCode.equals(step.cabinetTypeCode)) {
                break;
            }
            if (started && "OPERATION".equals(step.stepType)) {
                result.add(step);
            }
        }
        return result;
    }
}
