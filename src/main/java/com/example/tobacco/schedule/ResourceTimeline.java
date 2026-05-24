package com.example.tobacco.schedule;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 资源时间轴，负责维护所有工序、柜位、柜组互斥资源、喂丝机的占用时间。
 */
public class ResourceTimeline {
    /** 资源Key到占用时间段列表。 */
    private final Map<String, List<TimeBlock>> blocksByResource = new HashMap<>();

    /**
     * 判断单个资源在指定时间段是否空闲。
     *
     * @param resourceKey 资源Key
     * @param start 开始时间
     * @param end 结束时间
     * @return true 表示空闲
     */
    public boolean isAvailable(String resourceKey, LocalDateTime start, LocalDateTime end) {
        if (resourceKey == null || start == null || end == null || !end.isAfter(start)) {
            return true;
        }
        for (TimeBlock block : blocksByResource.getOrDefault(resourceKey, new ArrayList<>())) {
            // 两个半开区间 [start, end) 和 [block.start, block.end) 有交集即冲突。
            if (start.isBefore(block.end) && end.isAfter(block.start)) {
                return false;
            }
        }
        return true;
    }

    /**
     * 判断多个资源在指定时间段是否全部空闲。
     *
     * @param resourceKeys 资源Key集合
     * @param start 开始时间
     * @param end 结束时间
     * @return true 表示全部空闲
     */
    public boolean isAllAvailable(Collection<String> resourceKeys, LocalDateTime start, LocalDateTime end) {
        if (resourceKeys == null || resourceKeys.isEmpty()) {
            return true;
        }
        for (String resourceKey : resourceKeys) {
            if (!isAvailable(resourceKey, start, end)) {
                return false;
            }
        }
        return true;
    }

    /**
     * 添加资源占用。
     *
     * @param resourceKey 资源Key
     * @param start 开始时间
     * @param end 结束时间
     */
    public void add(String resourceKey, LocalDateTime start, LocalDateTime end) {
        if (resourceKey == null || start == null || end == null || !end.isAfter(start)) {
            return;
        }
        blocksByResource.computeIfAbsent(resourceKey, key -> new ArrayList<>()).add(new TimeBlock(start, end));
        blocksByResource.get(resourceKey).sort(Comparator.comparing(block -> block.start));
    }

    /**
     * 同时添加多个资源占用。
     *
     * @param resourceKeys 资源Key集合
     * @param start 开始时间
     * @param end 结束时间
     */
    public void addAll(Collection<String> resourceKeys, LocalDateTime start, LocalDateTime end) {
        if (resourceKeys == null) {
            return;
        }
        for (String resourceKey : resourceKeys) {
            add(resourceKey, start, end);
        }
    }

    /**
     * 从指定时间以后查找单个资源最早可用开始时间。
     *
     * @param resourceKey 资源Key
     * @param earliest 最早开始时间
     * @param durationMin 持续分钟
     * @return 最早可用开始时间
     */
    public LocalDateTime findEarliestAvailable(String resourceKey, LocalDateTime earliest, int durationMin) {
        List<String> keys = new ArrayList<>();
        keys.add(resourceKey);
        return findEarliestAvailable(keys, earliest, durationMin);
    }

    /**
     * 从指定时间以后查找多个资源同时空闲的最早开始时间。
     * 用于“柜位资源 + 柜组互斥资源”等联合试排。
     *
     * @param resourceKeys 资源Key集合
     * @param earliest 最早开始时间
     * @param durationMin 持续分钟
     * @return 多个资源同时可用的最早开始时间
     */
    public LocalDateTime findEarliestAvailable(Collection<String> resourceKeys, LocalDateTime earliest, int durationMin) {
        if (durationMin <= 0 || resourceKeys == null || resourceKeys.isEmpty()) {
            return earliest;
        }
        LocalDateTime cursor = earliest;
        for (int i = 0; i < 10000; i++) {
            LocalDateTime end = cursor.plusMinutes(durationMin);
            if (isAllAvailable(resourceKeys, cursor, end)) {
                return cursor;
            }
            LocalDateTime next = nextConflictEnd(resourceKeys, cursor, end);
            if (next == null || !next.isAfter(cursor)) {
                cursor = cursor.plusMinutes(1);
            } else {
                cursor = next;
            }
        }
        throw new IllegalStateException("资源时间轴查找最早空闲时间失败，可能存在异常占用窗口");
    }

    /**
     * 返回指定窗口内发生冲突的占用块最晚结束时间。
     *
     * @param resourceKeys 资源Key集合
     * @param start 窗口开始
     * @param end 窗口结束
     * @return 冲突结束时间；没有冲突时返回 null
     */
    public LocalDateTime nextConflictEnd(Collection<String> resourceKeys, LocalDateTime start, LocalDateTime end) {
        if (resourceKeys == null || resourceKeys.isEmpty()) {
            return null;
        }
        LocalDateTime result = null;
        for (String resourceKey : resourceKeys) {
            LocalDateTime conflictEnd = nextConflictEnd(resourceKey, start, end);
            if (conflictEnd != null && (result == null || conflictEnd.isAfter(result))) {
                result = conflictEnd;
            }
        }
        return result;
    }

    /**
     * 返回单个资源在指定窗口内发生冲突的占用块最晚结束时间。
     *
     * @param resourceKey 资源Key
     * @param start 窗口开始
     * @param end 窗口结束
     * @return 冲突结束时间；没有冲突时返回 null
     */
    public LocalDateTime nextConflictEnd(String resourceKey, LocalDateTime start, LocalDateTime end) {
        LocalDateTime result = null;
        if (resourceKey == null || start == null || end == null || !end.isAfter(start)) {
            return null;
        }
        for (TimeBlock block : blocksByResource.getOrDefault(resourceKey, new ArrayList<>())) {
            if (start.isBefore(block.end) && end.isAfter(block.start)) {
                if (result == null || block.end.isAfter(result)) {
                    result = block.end;
                }
            }
        }
        return result;
    }

    /**
     * 复制资源时间轴，用于候选路线试排，避免污染正式结果。
     *
     * @return 时间轴副本
     */
    public ResourceTimeline copy() {
        ResourceTimeline copy = new ResourceTimeline();
        for (Map.Entry<String, List<TimeBlock>> entry : blocksByResource.entrySet()) {
            List<TimeBlock> list = new ArrayList<>();
            for (TimeBlock block : entry.getValue()) {
                list.add(new TimeBlock(block.start, block.end));
            }
            copy.blocksByResource.put(entry.getKey(), list);
        }
        return copy;
    }

    /**
     * 内部时间段对象。
     */
    private static class TimeBlock {
        /** 开始时间。 */
        private final LocalDateTime start;
        /** 结束时间。 */
        private final LocalDateTime end;

        /**
         * 构造时间段。
         *
         * @param start 开始时间
         * @param end 结束时间
         */
        private TimeBlock(LocalDateTime start, LocalDateTime end) {
            this.start = start;
            this.end = end;
        }
    }
}
