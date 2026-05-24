package com.example.tobacco.schedule.ortools;

import com.example.tobacco.schedule.model.BatchJob;
import com.example.tobacco.schedule.model.RoutePlan;
import com.google.ortools.sat.BoolVar;
import com.google.ortools.sat.IntVar;
import com.google.ortools.sat.LinearExpr;
import com.google.ortools.sat.LinearExprBuilder;
import org.springframework.stereotype.Component;

/**
 * 集中构建全局目标函数，避免目标权重散落在业务代码中。
 */
@Component
public class ScheduleObjectiveBuilder {
    private static final long W_MAKESPAN = 100_000L;
    private static final long W_TOTAL_COMPLETION = 100L;
    private static final long W_TOTAL_WAITING = 10L;
    private static final long W_STANDARD_STAY_DEVIATION = 1L;
    private static final long W_CROSS_LINE = 25L;
    private static final long W_TIE_BREAKER = 1L;

    public void minimize(CpModelBuilder.ModelBuildResult build) {
        LinearExprBuilder objective = LinearExpr.newBuilder();
        objective.addTerm(build.makespan, W_MAKESPAN);
        objective.addTerm(build.totalCompletion, W_TOTAL_COMPLETION);
        objective.addTerm(build.totalWaiting, W_TOTAL_WAITING);
//        objective.addTerm(build.standardStayDeviation, W_STANDARD_STAY_DEVIATION);
//
//        for (BatchJob job : build.problem.batchJobs) {
//            for (RoutePlan route : job.routePlans) {
//                BoolVar selected = build.routeSelected.get(route);
//                objective.addTerm(selected, route.crossLinePenalty * W_CROSS_LINE + route.tieBreakerPenalty * W_TIE_BREAKER);
//            }
//        }
        build.model.minimize(objective.build());
    }
}
