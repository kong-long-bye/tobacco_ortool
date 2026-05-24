package com.example.tobacco.schedule;

import com.example.tobacco.schedule.model.RouteGraph;
import com.example.tobacco.schedule.model.ScheduleConfig;
import org.springframework.stereotype.Service;

/**
 * 路线图构建器，将 A/B 线路工序和柜位节点组织成可搜索的路线图。
 */
@Service
public class RouteGraphBuilder {

    /**
     * 构建路线图。
     *
     * @param config 排班配置快照
     * @return 路线图
     */
    public RouteGraph build(ScheduleConfig config) {
        return new RouteGraph(config.routeStepsByLineCode);
    }
}
