package com.example.tobacco.schedule;

import com.example.tobacco.entity.BatchAllowedRouteSegment;
import com.example.tobacco.entity.CabinetGroup;
import com.example.tobacco.entity.ProductionBatch;
import com.example.tobacco.entity.ProductionLine;
import com.example.tobacco.mapper.BatchAllowedRouteSegmentMapper;
import com.example.tobacco.schedule.model.RouteCandidate;
import com.example.tobacco.schedule.model.RouteGraph;
import com.example.tobacco.schedule.model.ScheduleConfig;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 候选路线生成器，支持 A/B 前段、中段、后段在柜位交汇点混线。
 * 柜组和柜位均来自数据库配置，不按具体柜组编码写业务判断。
 */
@Service
public class RouteCandidateBuilder {
    private final BatchAllowedRouteSegmentMapper segmentMapper;

    /**
     * 构造函数。
     *
     * @param segmentMapper 批次可用线路片段 Mapper
     */
    public RouteCandidateBuilder(BatchAllowedRouteSegmentMapper segmentMapper) {
        this.segmentMapper = segmentMapper;
    }

    /**
     * 生成批次候选路线。
     *
     * @param batch 批次
     * @param config 排班配置
     * @param graph 路线图
     * @return 候选路线列表
     */
    public List<RouteCandidate> build(ProductionBatch batch, ScheduleConfig config, RouteGraph graph) {
        Set<Long> allowedLineIds = resolveAllowedLineIds(batch, config);
        List<RouteCandidate> result = new ArrayList<>();

        String premixTypeCode = config.resolveCabinetTypeCode("PREMIX");
        String leafTypeCode = config.resolveCabinetTypeCode("LEAF_STORAGE");
        String silkTypeCode = config.resolveCabinetTypeCode("SILK_STORAGE");
        List<CabinetGroup> premixGroups = config.groupsByRole("PREMIX");
        List<CabinetGroup> leafGroups = config.groupsByRole("LEAF_STORAGE");
        List<CabinetGroup> silkGroups = config.groupsByRole("SILK_STORAGE");

        for (Long frontLineId : allowedLineIds) {
            ProductionLine frontLine = config.lineById.get(frontLineId);
            if (frontLine == null) {
                continue;
            }
            for (CabinetGroup premixGroup : premixGroups) {
                if (!config.canEnter(premixGroup.id, frontLineId)) {
                    continue;
                }
                for (Long middleLineId : resolvePremixOutputLineIds(premixGroup, allowedLineIds, config)) {
                    ProductionLine middleLine = config.lineById.get(middleLineId);
                    if (middleLine == null) {
                        continue;
                    }
                    for (Long rearLineId : allowedLineIds) {
                        ProductionLine rearLine = config.lineById.get(rearLineId);
                        if (rearLine == null) {
                            continue;
                        }
                        List<CabinetGroup> leafCandidates = filterLeafGroups(leafGroups, middleLineId, rearLineId, config);
                        if (leafCandidates.isEmpty()) {
                            continue;
                        }
                        List<CabinetGroup> silkCandidates = filterSilkGroups(silkGroups, rearLineId, config);
                        if (silkCandidates.isEmpty()) {
                            continue;
                        }

                        RouteCandidate candidate = new RouteCandidate();
                        candidate.frontLineId = frontLineId;
                        candidate.frontLineCode = frontLine.lineCode;
                        candidate.premixTypeCode = premixTypeCode;
                        candidate.premixGroup = premixGroup;
                        candidate.middleLineId = middleLineId;
                        candidate.middleLineCode = middleLine.lineCode;
                        candidate.leafStorageTypeCode = leafTypeCode;
                        candidate.leafStorageGroups = leafCandidates;
                        candidate.leafStorageGroup = leafCandidates.get(0);
                        candidate.rearLineId = rearLineId;
                        candidate.rearLineCode = rearLine.lineCode;
                        candidate.silkStorageTypeCode = silkTypeCode;
                        candidate.silkStorageGroups = silkCandidates;
                        candidate.silkStorageGroup = silkCandidates.get(0);
                        candidate.routeName = frontLine.lineCode + "前段 -> 预混柜" + premixGroup.groupCode
                                + " -> " + middleLine.lineCode + "中段 -> 储叶柜候选" + leafCandidates.size() + "组"
                                + " -> " + rearLine.lineCode + "后段 -> 贮丝柜候选" + silkCandidates.size() + "组";
                        result.add(candidate);
                    }
                }
            }
        }
        return result;
    }

    private List<CabinetGroup> filterLeafGroups(List<CabinetGroup> groups,
                                                Long inputLineId,
                                                Long outputLineId,
                                                ScheduleConfig config) {
        List<CabinetGroup> result = new ArrayList<>();
        for (CabinetGroup group : groups) {
            if (config.canEnter(group.id, inputLineId) && config.canExit(group.id, outputLineId)) {
                result.add(group);
            }
        }
        return result;
    }

    private List<CabinetGroup> filterSilkGroups(List<CabinetGroup> groups,
                                                Long inputLineId,
                                                ScheduleConfig config) {
        List<CabinetGroup> result = new ArrayList<>();
        for (CabinetGroup group : groups) {
            if (config.canEnter(group.id, inputLineId)) {
                result.add(group);
            }
        }
        return result;
    }

    private Set<Long> resolvePremixOutputLineIds(CabinetGroup premixGroup,
                                                 Set<Long> allowedLineIds,
                                                 ScheduleConfig config) {
        Set<Long> result = new LinkedHashSet<>();
        if (premixGroup.fixedOutputLineId != null) {
            if (allowedLineIds.contains(premixGroup.fixedOutputLineId)
                    && config.canExit(premixGroup.id, premixGroup.fixedOutputLineId)) {
                result.add(premixGroup.fixedOutputLineId);
            }
            return result;
        }
        for (Long lineId : allowedLineIds) {
            if (config.canExit(premixGroup.id, lineId)) {
                result.add(lineId);
            }
        }
        return result;
    }

    /**
     * 解析批次允许使用的线路ID集合。
     *
     * @param batch 批次
     * @param config 排班配置
     * @return 允许线路ID集合
     */
    private Set<Long> resolveAllowedLineIds(ProductionBatch batch, ScheduleConfig config) {
        Set<Long> result = new LinkedHashSet<>();
        String mode = batch.routeMode == null ? "AB_ALLOWED" : batch.routeMode;
        if ("A_ONLY".equals(mode)) {
            addLineId(result, config, "A");
        } else if ("B_ONLY".equals(mode)) {
            addLineId(result, config, "B");
        } else if ("CUSTOM".equals(mode)) {
            for (BatchAllowedRouteSegment segment : segmentMapper.selectList(batch.id, null)) {
                if (segment.lineId != null && config.lineById.containsKey(segment.lineId)) {
                    result.add(segment.lineId);
                }
            }
            // 如果 CUSTOM 没有配置片段，为了避免空路线，退回全部启用线路。
            if (result.isEmpty()) {
                result.addAll(config.lineById.keySet());
            }
        } else {
            result.addAll(config.lineById.keySet());
        }
        return result;
    }

    /**
     * 将指定线路编码对应的ID加入集合。
     *
     * @param target 目标集合
     * @param config 排班配置
     * @param lineCode 线路编码
     */
    private void addLineId(Set<Long> target, ScheduleConfig config, String lineCode) {
        ProductionLine line = config.lineByCode.get(lineCode);
        if (line != null) {
            target.add(line.id);
        }
    }
}
