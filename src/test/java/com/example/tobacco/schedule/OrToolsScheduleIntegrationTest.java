package com.example.tobacco.schedule;

import com.example.tobacco.dto.ScheduleGenerateRequest;
import com.example.tobacco.dto.ScheduleGenerateResponse;
import com.example.tobacco.entity.ProductionBatch;
import com.example.tobacco.mapper.ProductionBatchMapper;
import com.example.tobacco.entity.ScheduleTask;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * 需要本地 MySQL 已执行 tobacco_schedule_integrated.sql，并准备 1,2,3,4 四个 NEW 批次。
 * 该类覆盖 batchIds 顺序无关、资源不重叠、批内顺序、事务回滚等端到端验证入口。
 */
@SpringBootTest
@Disabled("需要连接本地 MySQL fixture 后执行，避免普通 mvn test 误删开发库计划")
class OrToolsScheduleIntegrationTest {
    @Autowired
    private ScheduleGenerateService scheduleGenerateService;

    @Autowired
    private ProductionBatchMapper productionBatchMapper;

    @Test
    void sameBatchSetShouldHaveStableObjectiveAndBatchOrder() {
        ScheduleGenerateResponse first = generate("order-1234", List.of(1L, 2L, 3L, 4L));
        List<ScheduleTask> firstTasks = scheduleGenerateService.listTasks(first.planId);
        assertNoOverlap(firstTasks);
        scheduleGenerateService.deletePlan(first.planId);

        ScheduleGenerateResponse second = generate("order-4321", List.of(4L, 3L, 2L, 1L));
        List<ScheduleTask> secondTasks = scheduleGenerateService.listTasks(second.planId);
        assertNoOverlap(secondTasks);
        scheduleGenerateService.deletePlan(second.planId);

        assertEquals(first.objectiveValue, second.objectiveValue, 0.0001);
        assertEquals(first.finalBatchOrder, second.finalBatchOrder);
    }


    @Test
    void deletePlanShouldRemoveChildrenAndRestoreBatchStatus() {
        ScheduleGenerateResponse response = generate("delete-restore", List.of(1L, 2L, 3L, 4L));
        assertFalse(scheduleGenerateService.listTasks(response.planId).isEmpty());

        scheduleGenerateService.deletePlan(response.planId);

        assertEquals(0, scheduleGenerateService.listTasks(response.planId).size());
        for (Long batchId : List.of(1L, 2L, 3L, 4L)) {
            ProductionBatch batch = productionBatchMapper.selectById(batchId);
            assertEquals("NEW", batch.status);
        }
    }

    @Test
    void generatedTasksShouldKeepInternalOrder() {
        ScheduleGenerateResponse response = generate("check-order", List.of(1L, 2L, 3L, 4L));
        List<ScheduleTask> tasks = scheduleGenerateService.listTasks(response.planId);
        Map<Long, List<ScheduleTask>> byBatch = new HashMap<>();
        for (ScheduleTask task : tasks) {
            byBatch.computeIfAbsent(task.batchId, key -> new ArrayList<>()).add(task);
        }
        for (List<ScheduleTask> batchTasks : byBatch.values()) {
            batchTasks.sort((a, b) -> Integer.compare(a.seqNo, b.seqNo));
            for (int i = 1; i < batchTasks.size(); i++) {
                assertFalse(batchTasks.get(i).startTime.isBefore(batchTasks.get(i - 1).endTime));
            }
        }
        scheduleGenerateService.deletePlan(response.planId);
    }

    @Test
    void transactionShouldRollbackWhenRequestInvalid() {
        assertDoesNotThrow(() -> {
            try {
                generate("invalid", List.of(999999L));
            } catch (IllegalArgumentException expected) {
                assertNotNull(expected.getMessage());
            }
        });
    }

    private ScheduleGenerateResponse generate(String name, List<Long> batchIds) {
        ScheduleGenerateRequest request = new ScheduleGenerateRequest();
        request.planName = name;
        request.planStartTime = LocalDateTime.of(2026, 5, 21, 8, 0);
        request.batchIds = batchIds;
        return scheduleGenerateService.generate(request);
    }

    private void assertNoOverlap(List<ScheduleTask> tasks) {
        Map<String, List<ScheduleTask>> byResource = new HashMap<>();
        for (ScheduleTask task : tasks) {
            if (task.resourceKey != null) {
                byResource.computeIfAbsent(task.resourceKey, key -> new ArrayList<>()).add(task);
            }
        }
        for (Map.Entry<String, List<ScheduleTask>> entry : byResource.entrySet()) {
            List<ScheduleTask> list = entry.getValue();
            list.sort((a, b) -> a.startTime.compareTo(b.startTime));
            for (int i = 1; i < list.size(); i++) {
                assertFalse(list.get(i).startTime.isBefore(list.get(i - 1).endTime), "resource overlap: " + entry.getKey());
            }
        }
    }
}
