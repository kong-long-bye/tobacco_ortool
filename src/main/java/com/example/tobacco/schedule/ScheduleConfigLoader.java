package com.example.tobacco.schedule;

import com.example.tobacco.entity.BatchCabinetRule;
import com.example.tobacco.entity.Cabinet;
import com.example.tobacco.entity.CabinetGroup;
import com.example.tobacco.entity.CabinetGroupEntryLine;
import com.example.tobacco.entity.CabinetGroupExitLine;
import com.example.tobacco.entity.CabinetType;
import com.example.tobacco.entity.ProductionLine;
import com.example.tobacco.mapper.BatchCabinetRuleMapper;
import com.example.tobacco.mapper.CabinetGroupEntryLineMapper;
import com.example.tobacco.mapper.CabinetGroupExitLineMapper;
import com.example.tobacco.mapper.CabinetGroupMapper;
import com.example.tobacco.mapper.CabinetMapper;
import com.example.tobacco.mapper.CabinetTypeMapper;
import com.example.tobacco.mapper.ProductionLineMapper;
import com.example.tobacco.mapper.ScheduleConfigMapper;
import com.example.tobacco.schedule.model.RouteStepView;
import com.example.tobacco.schedule.model.ScheduleConfig;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 排班配置加载器，负责一次性读取排班算法需要的基础配置。
 */
@Service
public class ScheduleConfigLoader {
    private final ProductionLineMapper productionLineMapper;
    private final CabinetTypeMapper cabinetTypeMapper;
    private final CabinetGroupMapper cabinetGroupMapper;
    private final CabinetMapper cabinetMapper;
    private final CabinetGroupEntryLineMapper entryLineMapper;
    private final CabinetGroupExitLineMapper exitLineMapper;
    private final BatchCabinetRuleMapper batchCabinetRuleMapper;
    private final ScheduleConfigMapper scheduleConfigMapper;

    /**
     * 构造函数，注入配置相关 Mapper。
     */
    public ScheduleConfigLoader(ProductionLineMapper productionLineMapper,
                                CabinetTypeMapper cabinetTypeMapper,
                                CabinetGroupMapper cabinetGroupMapper,
                                CabinetMapper cabinetMapper,
                                CabinetGroupEntryLineMapper entryLineMapper,
                                CabinetGroupExitLineMapper exitLineMapper,
                                BatchCabinetRuleMapper batchCabinetRuleMapper,
                                ScheduleConfigMapper scheduleConfigMapper) {
        this.productionLineMapper = productionLineMapper;
        this.cabinetTypeMapper = cabinetTypeMapper;
        this.cabinetGroupMapper = cabinetGroupMapper;
        this.cabinetMapper = cabinetMapper;
        this.entryLineMapper = entryLineMapper;
        this.exitLineMapper = exitLineMapper;
        this.batchCabinetRuleMapper = batchCabinetRuleMapper;
        this.scheduleConfigMapper = scheduleConfigMapper;
    }

    /**
     * 加载基础配置快照。
     *
     * @return 排班配置快照
     */
    public ScheduleConfig load() {
        ScheduleConfig config = new ScheduleConfig();

        // 加载生产线。
        for (ProductionLine line : productionLineMapper.selectList(null)) {
            if (line.enabled == null || line.enabled == 1) {
                config.lineById.put(line.id, line);
                config.lineByCode.put(line.lineCode, line);
            }
        }

        // 加载柜位类型
        for (CabinetType type : cabinetTypeMapper.selectList(null)) {
            config.cabinetTypeById.put(type.id, type);//
            config.cabinetTypeByCode.put(type.typeCode, type);
        }

        // 加载柜组，并按数据库柜位类型编码分组。
        for (CabinetGroup group : cabinetGroupMapper.selectList(null, null)) {
            if (group.enabled == null || group.enabled == 1) {
                config.groupById.put(group.id, group);
                CabinetType type = config.cabinetTypeById.get(group.cabinetTypeId);
                if (type != null) {
                    config.groupsByTypeCode.computeIfAbsent(type.typeCode, key -> new java.util.ArrayList<>()).add(group);
                }
            }
        }

        // 加载柜位，并按柜组分组。
        for (Cabinet cabinet : cabinetMapper.selectList(null, null)) {
            if (cabinet.enabled == null || cabinet.enabled == 1) {
                config.cabinetById.put(cabinet.id, cabinet);
                config.cabinetsByGroupId.computeIfAbsent(cabinet.cabinetGroupId, key -> new java.util.ArrayList<>()).add(cabinet);
            }
        }
        for (List<Cabinet> cabinets : config.cabinetsByGroupId.values()) {
            cabinets.sort(Comparator.comparing(c -> c.seqNo == null ? 0 : c.seqNo));
        }

        // 加载柜组可进入线路。
        for (CabinetGroupEntryLine item : entryLineMapper.selectList(null)) {
            config.entryLineIdsByGroupId.computeIfAbsent(item.cabinetGroupId, key -> new java.util.HashSet<>()).add(item.lineId);
        }

        // 加载柜组可出线路。
        for (CabinetGroupExitLine item : exitLineMapper.selectList(null)) {
            config.exitLineIdsByGroupId.computeIfAbsent(item.cabinetGroupId, key -> new java.util.HashSet<>()).add(item.lineId);
        }

        // 加载带工序名称的路线步骤。
        for (RouteStepView step : scheduleConfigMapper.selectRouteStepViews()) {
            config.routeStepsByLineCode.computeIfAbsent(step.lineCode, key -> new java.util.ArrayList<>()).add(step);
        }
        // 所有算法遍历入口都做确定性排序，避免输入 batchIds 顺序外的随机性。
        for (List<CabinetGroup> groups : config.groupsByTypeCode.values()) {
            groups.sort(Comparator.comparing((CabinetGroup g) -> g.groupCode == null ? "" : g.groupCode)
                    .thenComparing(g -> g.id == null ? Long.MAX_VALUE : g.id));
        }
        for (List<RouteStepView> steps : config.routeStepsByLineCode.values()) {
            steps.sort(Comparator.comparing((RouteStepView s) -> s.seqNo == null ? 0 : s.seqNo)
                    .thenComparing(s -> s.routeId == null ? Long.MAX_VALUE : s.routeId));
        }
        return config;
    }

    /**
     * 加载某个批次的柜位停留规则。
     *
     * @param batchId 批次ID
     * @return 柜位类型ID到规则的映射
     */
    public Map<Long, BatchCabinetRule> loadBatchCabinetRules(Long batchId) {
        Map<Long, BatchCabinetRule> result = new HashMap<>();
        for (BatchCabinetRule rule : batchCabinetRuleMapper.selectList(batchId, null)) {
            result.put(rule.cabinetTypeId, rule);
        }
        return result;
    }
}
