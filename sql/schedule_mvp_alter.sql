-- =========================================================
-- 排班核心 MVP 最小字段补丁
-- 说明：已有 schedule_task 表缺少清柜任务枚举、资源Key和任务顺序号。
-- 如果直接使用更新后的 tobacco_schedule_integrated.sql 初始化数据库，则不需要执行本文件。
-- 如果数据库已经存在，请执行本文件。
-- =========================================================

ALTER TABLE schedule_task
    MODIFY task_type ENUM('PROCESS', 'IN_CABINET', 'STAY_CABINET', 'OUT_CABINET', 'CLEAR_CABINET', 'FEED') NOT NULL COMMENT '任务类型';

ALTER TABLE schedule_task
    ADD COLUMN resource_key VARCHAR(120) NULL COMMENT '资源Key，例如 PROCESS:A:切片、CABINET:1129.1、FEEDER:DEFAULT' AFTER task_name;

ALTER TABLE schedule_task
    ADD COLUMN seq_no INT NOT NULL DEFAULT 0 COMMENT '任务顺序号' AFTER duration_min;
