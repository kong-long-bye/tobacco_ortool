-- =========================================================
-- OR-Tools CP-SAT 全局优化排班补丁
-- 适用于已经执行旧版 tobacco_schedule_integrated.sql 的库。
-- 新库可直接使用更新后的 tobacco_schedule_integrated.sql。
-- =========================================================

ALTER TABLE production_batch
    MODIFY status ENUM('NEW', 'SCHEDULING', 'SCHEDULED', 'FINISHED') NOT NULL DEFAULT 'NEW' COMMENT '批次状态';

ALTER TABLE schedule_plan
    MODIFY status ENUM('DRAFT', 'SCHEDULING', 'GENERATED', 'CONFIRMED') NOT NULL DEFAULT 'DRAFT' COMMENT '方案状态';

ALTER TABLE schedule_plan
    ADD COLUMN plan_end_time DATETIME NULL COMMENT '计划结束时间' AFTER plan_start_time,
    ADD COLUMN objective_value DECIMAL(20,4) NULL COMMENT 'OR-Tools目标值' AFTER status,
    ADD COLUMN solver_status VARCHAR(30) NULL COMMENT '求解器状态' AFTER objective_value,
    ADD COLUMN solve_time_millis BIGINT NULL COMMENT '求解耗时ms' AFTER solver_status;

ALTER TABLE schedule_task
    MODIFY task_type ENUM('PROCESS', 'IN_CABINET', 'STAY_CABINET', 'OUT_CABINET', 'CLEAR_CABINET', 'FEED') NOT NULL COMMENT '任务类型';

ALTER TABLE schedule_task
    ADD COLUMN line_code VARCHAR(20) NULL COMMENT '线路编码冗余字段' AFTER line_id,
    ADD COLUMN cabinet_code VARCHAR(50) NULL COMMENT '柜位编码冗余字段' AFTER cabinet_id,
    ADD COLUMN resource_key VARCHAR(120) NULL COMMENT '资源Key，例如 PROCESS:A:切片、CABINET:1129.1、FEEDER:4254.1' AFTER task_name,
    ADD COLUMN seq_no INT NOT NULL DEFAULT 0 COMMENT '任务顺序号' AFTER duration_min;

ALTER TABLE cabinet_occupancy
    ADD COLUMN cabinet_group_id BIGINT NULL COMMENT '柜组ID' AFTER cabinet_id,
    ADD COLUMN release_time DATETIME NULL COMMENT '清柜完成后的柜位释放时间' AFTER out_finish_time;

UPDATE cabinet_occupancy co
JOIN cabinet c ON c.id = co.cabinet_id
SET co.cabinet_group_id = c.cabinet_group_id
WHERE co.cabinet_group_id IS NULL;

ALTER TABLE cabinet_occupancy
    MODIFY cabinet_group_id BIGINT NOT NULL COMMENT '柜组ID',
    ADD CONSTRAINT fk_occ_group FOREIGN KEY (cabinet_group_id) REFERENCES cabinet_group(id),
    ADD INDEX idx_occ_group_time (cabinet_group_id, in_start_time, release_time);
