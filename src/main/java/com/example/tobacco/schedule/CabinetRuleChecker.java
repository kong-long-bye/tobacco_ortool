package com.example.tobacco.schedule;

import com.example.tobacco.entity.BatchCabinetRule;
import com.example.tobacco.entity.CabinetGroup;
import com.example.tobacco.entity.ProductionBatch;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Map;

/**
 * 柜位规则检查器，负责容量、单柜单批、不拆柜和停留时间规则。
 */
@Service
public class CabinetRuleChecker {

    /**
     * 检查批次数量是否能放入柜组。
     *
     * @param batch 批次
     * @param group 柜组
     */
    public void checkCapacity(ProductionBatch batch, CabinetGroup group) {
        if (group.capacityKg == null) {
            throw new IllegalArgumentException("柜组" + group.groupCode + "未配置容量");
        }
        if (batch.quantityKg.compareTo(group.capacityKg) > 0 && (group.allowSplit == null || group.allowSplit == 0)) {
            throw new IllegalArgumentException("批次" + batch.batchNo + "数量" + batch.quantityKg
                    + "kg超过柜组" + group.groupCode + "单柜容量" + group.capacityKg + "kg，且不允许拆柜");
        }
    }

    /**
     * 获取某类柜的批次停留规则；没有配置时返回默认规则，保证 MVP 可运行。
     *
     * @param rules 批次规则映射
     * @param cabinetTypeId 柜位类型ID
     * @return 停留规则
     */
    public BatchCabinetRule resolveRule(Map<Long, BatchCabinetRule> rules, Long cabinetTypeId) {
        BatchCabinetRule rule = rules.get(cabinetTypeId);
        if (rule != null) {
            return rule;
        }
        BatchCabinetRule defaultRule = new BatchCabinetRule();
        defaultRule.cabinetTypeId = cabinetTypeId;
        defaultRule.required = 1;
        defaultRule.minStayMin = 60;
        defaultRule.standardStayMin = 90;
        defaultRule.maxStayMin = 120;
        defaultRule.allowEarlyOut = 0;
        defaultRule.timeStartPoint = "入柜完成时";
        defaultRule.timeEndPoint = "开始出柜时";
        return defaultRule;
    }

    /**
     * 检查停留规则是否完整。
     *
     * @param rule 批次柜位规则
     */
    public void checkStayRule(BatchCabinetRule rule) {
        if (rule.required != null && rule.required == 0) {
            throw new IllegalArgumentException("批次规则配置为不需要该类柜，不能排入该柜");
        }
        if (rule.minStayMin == null || rule.standardStayMin == null || rule.maxStayMin == null) {
            throw new IllegalArgumentException("批次柜位停留时间规则不完整");
        }
        if (rule.minStayMin < 0 || rule.standardStayMin < rule.minStayMin || rule.maxStayMin < rule.standardStayMin) {
            throw new IllegalArgumentException("批次柜位停留时间规则不合法");
        }
    }
}
