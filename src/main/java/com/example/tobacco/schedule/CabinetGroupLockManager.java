package com.example.tobacco.schedule;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * 储叶柜柜组方向锁管理器。
 * 规则：同一柜组在方向锁定窗口内只能向同一条线路出柜，锁定按柜组维度维护，
 * 锁定窗口从该柜组第一次开始出柜起，到该柜组相关柜位全部清空后结束。
 */
public class CabinetGroupLockManager {
    /** 柜组ID到方向锁窗口列表。 */
    private final Map<Long, List<LockWindow>> windowsByGroupId = new HashMap<>();

    /**
     * 查找满足方向锁约束的最早出柜开始时间。
     *
     * @param groupId 柜组ID
     * @param outputLineId 出线ID
     * @param desiredStart 期望出柜开始时间
     * @param lockDurationMin 方向锁持续分钟，通常为出柜到清柜完成
     * @return 满足方向锁的最早开始时间
     */
    public LocalDateTime findEarliestAllowed(Long groupId, Long outputLineId, LocalDateTime desiredStart, int lockDurationMin) {
        if (groupId == null || outputLineId == null || desiredStart == null || lockDurationMin <= 0) {
            return desiredStart;
        }
        LocalDateTime cursor = desiredStart;
        boolean moved;
        do {
            moved = false;
            LocalDateTime end = cursor.plusMinutes(lockDurationMin);
            for (LockWindow window : windowsByGroupId.getOrDefault(groupId, new ArrayList<>())) {
                boolean overlap = cursor.isBefore(window.end) && end.isAfter(window.start);
                boolean sameLine = outputLineId.equals(window.outputLineId);
                if (overlap && !sameLine) {
                    // 与反方向锁冲突时，移动到该锁结束以后再次检查。
                    cursor = window.end;
                    moved = true;
                    break;
                }
            }
        } while (moved);
        return cursor;
    }

    /**
     * 添加方向锁窗口。
     * 兼容旧调用：锁窗口按出柜开始到释放完成记录。
     *
     * @param groupId 柜组ID
     * @param outputLineId 出线ID
     * @param start 锁定开始时间
     * @param end 锁定结束时间
     */
    public void addLock(Long groupId, Long outputLineId, LocalDateTime start, LocalDateTime end) {
        addLock(groupId, outputLineId, start, start, end);
    }

    /**
     * 添加方向锁窗口，并使用完整柜位占用窗口把同方向锁合并到“柜组清空后解锁”。
     * 如果同方向批次的柜位占用与已有锁窗口相交或桥接，则锁持续到更晚释放时间，避免中途错误解锁。
     *
     * @param groupId 柜组ID
     * @param outputLineId 出线ID
     * @param occupyStart 柜位占用开始时间
     * @param lockStart 本批次开始出柜时间
     * @param releaseEnd 本批次柜位释放时间
     */
    public void addLock(Long groupId,
                        Long outputLineId,
                        LocalDateTime occupyStart,
                        LocalDateTime lockStart,
                        LocalDateTime releaseEnd) {
        if (groupId == null || outputLineId == null || occupyStart == null || lockStart == null
                || releaseEnd == null || !releaseEnd.isAfter(lockStart)) {
            return;
        }
        List<LockWindow> windows = windowsByGroupId.computeIfAbsent(groupId, key -> new ArrayList<>());
        LocalDateTime mergedStart = lockStart;
        LocalDateTime mergedEnd = releaseEnd;

        Iterator<LockWindow> iterator = windows.iterator();
        while (iterator.hasNext()) {
            LockWindow window = iterator.next();
            if (!outputLineId.equals(window.outputLineId)) {
                continue;
            }
            boolean rawLockOverlap = mergedStart.isBefore(window.end) && mergedEnd.isAfter(window.start);
            boolean occupancyBridgesWindow = occupyStart.isBefore(window.end) && mergedEnd.isAfter(window.start);
            boolean windowBridgesNewLock = window.start.isBefore(mergedEnd) && window.end.isAfter(lockStart);
            if (rawLockOverlap || occupancyBridgesWindow || windowBridgesNewLock) {
                if (window.start.isBefore(mergedStart)) {
                    mergedStart = window.start;
                }
                if (window.end.isAfter(mergedEnd)) {
                    mergedEnd = window.end;
                }
                iterator.remove();
            }
        }

        windows.add(new LockWindow(outputLineId, mergedStart, mergedEnd));
        windows.sort(Comparator.comparing(window -> window.start));
    }

    /**
     * 复制方向锁状态，用于候选路线试排。
     *
     * @return 方向锁副本
     */
    public CabinetGroupLockManager copy() {
        CabinetGroupLockManager copy = new CabinetGroupLockManager();
        for (Map.Entry<Long, List<LockWindow>> entry : windowsByGroupId.entrySet()) {
            List<LockWindow> list = new ArrayList<>();
            for (LockWindow window : entry.getValue()) {
                list.add(new LockWindow(window.outputLineId, window.start, window.end));
            }
            copy.windowsByGroupId.put(entry.getKey(), list);
        }
        return copy;
    }

    /**
     * 内部方向锁窗口。
     */
    private static class LockWindow {
        /** 出线ID。 */
        private final Long outputLineId;
        /** 锁开始时间。 */
        private final LocalDateTime start;
        /** 锁结束时间。 */
        private final LocalDateTime end;

        /**
         * 构造方向锁窗口。
         *
         * @param outputLineId 出线ID
         * @param start 锁开始
         * @param end 锁结束
         */
        private LockWindow(Long outputLineId, LocalDateTime start, LocalDateTime end) {
            this.outputLineId = outputLineId;
            this.start = start;
            this.end = end;
        }
    }
}
