package com.example.tobacco.schedule;

import com.example.tobacco.schedule.model.RouteCandidate;
import com.example.tobacco.schedule.model.RouteGraph;
import com.example.tobacco.schedule.model.RouteStepView;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 路线任务构建器，将候选路线拆分成前段、中段、后段普通工序链。
 */
@Service
public class RouteTaskBuilder {

    /**
     * 构建预混柜前普通工序。
     *
     * @param graph 路线图
     * @param candidate 候选路线
     * @return 普通工序列表
     */
    public List<RouteStepView> buildFrontSteps(RouteGraph graph, RouteCandidate candidate) {
        return graph.normalStepsBefore(candidate.frontLineCode, candidate.premixTypeCode);
    }

    /**
     * 构建预混柜到储叶柜之间的普通工序。
     *
     * @param graph 路线图
     * @param candidate 候选路线
     * @return 普通工序列表
     */
    public List<RouteStepView> buildMiddleSteps(RouteGraph graph, RouteCandidate candidate) {
        return graph.normalStepsBetween(candidate.middleLineCode, candidate.premixTypeCode, candidate.leafStorageTypeCode);
    }

    /**
     * 构建储叶柜到贮丝柜之间的普通工序。
     *
     * @param graph 路线图
     * @param candidate 候选路线
     * @return 普通工序列表
     */
    public List<RouteStepView> buildRearSteps(RouteGraph graph, RouteCandidate candidate) {
        return graph.normalStepsBetween(candidate.rearLineCode, candidate.leafStorageTypeCode, candidate.silkStorageTypeCode);
    }
}
