-- =========================================================
-- Tobacco Scheduling System - Integrated MySQL Script
-- Database: tobacco_schedule
-- MySQL Version: 8.0+
-- Charset: utf8mb4
-- =========================================================

CREATE DATABASE IF NOT EXISTS tobacco_schedule
DEFAULT CHARACTER SET utf8mb4
DEFAULT COLLATE utf8mb4_unicode_ci;

USE tobacco_schedule;

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

DROP TABLE IF EXISTS cabinet_occupancy;
DROP TABLE IF EXISTS schedule_task;
DROP TABLE IF EXISTS schedule_plan;
DROP TABLE IF EXISTS batch_cabinet_rule;
DROP TABLE IF EXISTS batch_allowed_route_segment;
DROP TABLE IF EXISTS production_batch;
DROP TABLE IF EXISTS cabinet;
DROP TABLE IF EXISTS cabinet_group_exit_line;
DROP TABLE IF EXISTS cabinet_group_entry_line;
DROP TABLE IF EXISTS cabinet_group;
DROP TABLE IF EXISTS line_process_route;
DROP TABLE IF EXISTS cabinet_type;
DROP TABLE IF EXISTS process_step;
DROP TABLE IF EXISTS production_line;

SET FOREIGN_KEY_CHECKS = 1;

-- =========================================================
-- 1. 生产线表
-- =========================================================
CREATE TABLE production_line (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
    line_code VARCHAR(20) NOT NULL UNIQUE COMMENT '线路编码，例如 A、B',
    line_name VARCHAR(50) NOT NULL COMMENT '线路名称，例如 A线、B线',
    enabled TINYINT NOT NULL DEFAULT 1 COMMENT '是否启用：1启用，0停用',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='生产线表';

-- =========================================================
-- 2. 工序表
-- =========================================================
CREATE TABLE process_step (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
    step_code VARCHAR(50) NOT NULL UNIQUE COMMENT '工序编码',
    step_name VARCHAR(100) NOT NULL COMMENT '工序名称',
    step_type ENUM('OPERATION', 'CABINET', 'RESOURCE') NOT NULL COMMENT '节点类型：普通工序、柜位节点、资源节点',
    enabled TINYINT NOT NULL DEFAULT 1 COMMENT '是否启用：1启用，0停用',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='工序基础表';

-- =========================================================
-- 3. 柜位类型表
-- =========================================================
CREATE TABLE cabinet_type (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
    type_code VARCHAR(50) NOT NULL UNIQUE COMMENT '柜位类型编码',
    type_name VARCHAR(50) NOT NULL COMMENT '柜位类型名称',
    predecessor_step_id BIGINT NULL COMMENT '前置工序ID',
    successor_step_id BIGINT NULL COMMENT '后续工序或资源ID',
    remark VARCHAR(255) NULL COMMENT '备注',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    CONSTRAINT fk_cabinet_type_pre_step FOREIGN KEY (predecessor_step_id) REFERENCES process_step(id),
    CONSTRAINT fk_cabinet_type_suc_step FOREIGN KEY (successor_step_id) REFERENCES process_step(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='柜位类型表';

-- =========================================================
-- 4. 线路工艺路线表
-- =========================================================
CREATE TABLE line_process_route (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
    line_id BIGINT NOT NULL COMMENT '线路ID',
    seq_no INT NOT NULL COMMENT '工序顺序',
    step_id BIGINT NOT NULL COMMENT '工序ID',
    cabinet_type_id BIGINT NULL COMMENT '如果该节点是柜位，则关联柜位类型',
    capacity_kg_per_hour DECIMAL(10,2) NULL COMMENT '生产能力kg/h，柜位节点可为空',
    capacity_desc VARCHAR(100) NULL COMMENT '生产能力描述',
    enabled TINYINT NOT NULL DEFAULT 1 COMMENT '是否启用：1启用，0停用',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    UNIQUE KEY uk_line_seq (line_id, seq_no),
    CONSTRAINT fk_route_line FOREIGN KEY (line_id) REFERENCES production_line(id),
    CONSTRAINT fk_route_step FOREIGN KEY (step_id) REFERENCES process_step(id),
    CONSTRAINT fk_route_cabinet_type FOREIGN KEY (cabinet_type_id) REFERENCES cabinet_type(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='线路工艺路线表';

-- =========================================================
-- 5. 柜组配置表
-- =========================================================
CREATE TABLE cabinet_group (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
    group_code VARCHAR(50) NOT NULL UNIQUE COMMENT '柜组编码，例如1129、2177',
    cabinet_type_id BIGINT NOT NULL COMMENT '柜位类型ID',
    fixed_output_line_id BIGINT NULL COMMENT '固定出线ID，没有固定出线则为空',

    capacity_kg DECIMAL(10,2) NOT NULL COMMENT '单柜容量kg',
    single_batch_per_cabinet TINYINT NOT NULL DEFAULT 1 COMMENT '是否单柜单批：1是，0否',
    allow_split TINYINT NOT NULL DEFAULT 0 COMMENT '是否允许多柜拆分：1是，0否',
    allow_multi_batch_in_group TINYINT NOT NULL DEFAULT 0 COMMENT '是否允许同一组多个批次：1是，0否',

    direction_lock_enabled TINYINT NOT NULL DEFAULT 0 COMMENT '是否参与组方向锁定：1是，0否',
    direction_lock_trigger ENUM('NONE', 'OUT_START') NOT NULL DEFAULT 'NONE' COMMENT '方向锁定触发点',
    direction_unlock_condition ENUM('NONE', 'BATCH_FINISHED', 'GROUP_EMPTY') NOT NULL DEFAULT 'NONE' COMMENT '方向解锁条件',

    in_speed_kg_min DECIMAL(10,2) NOT NULL COMMENT '入柜速度kg/min',
    out_speed_kg_min DECIMAL(10,2) NOT NULL COMMENT '出柜速度kg/min',
    feeder_speed_kg_min DECIMAL(10,2) NULL COMMENT '喂丝机处理速度kg/min，仅贮丝柜使用',
    clear_time_min INT NOT NULL DEFAULT 0 COMMENT '清柜时间min',
    need_cleaning TINYINT NOT NULL DEFAULT 0 COMMENT '是否需要清洗/换牌清理：1是，0否',
    can_supply_feeder TINYINT NOT NULL DEFAULT 0 COMMENT '是否可供给喂丝机：1是，0否',

    enabled TINYINT NOT NULL DEFAULT 1 COMMENT '是否启用：1启用，0停用',
    remark VARCHAR(255) NULL COMMENT '备注',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',

    CONSTRAINT fk_group_type FOREIGN KEY (cabinet_type_id) REFERENCES cabinet_type(id),
    CONSTRAINT fk_group_fixed_line FOREIGN KEY (fixed_output_line_id) REFERENCES production_line(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='柜组配置表';

-- =========================================================
-- 6. 柜组可进入线路表
-- =========================================================
CREATE TABLE cabinet_group_entry_line (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
    cabinet_group_id BIGINT NOT NULL COMMENT '柜组ID',
    line_id BIGINT NOT NULL COMMENT '可进入线路ID',
    UNIQUE KEY uk_group_entry_line (cabinet_group_id, line_id),
    CONSTRAINT fk_entry_group FOREIGN KEY (cabinet_group_id) REFERENCES cabinet_group(id),
    CONSTRAINT fk_entry_line FOREIGN KEY (line_id) REFERENCES production_line(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='柜组可进入线路表';

-- =========================================================
-- 7. 柜组可出线路表
-- =========================================================
CREATE TABLE cabinet_group_exit_line (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
    cabinet_group_id BIGINT NOT NULL COMMENT '柜组ID',
    line_id BIGINT NOT NULL COMMENT '可出线路ID',
    UNIQUE KEY uk_group_exit_line (cabinet_group_id, line_id),
    CONSTRAINT fk_exit_group FOREIGN KEY (cabinet_group_id) REFERENCES cabinet_group(id),
    CONSTRAINT fk_exit_line FOREIGN KEY (line_id) REFERENCES production_line(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='柜组可出线路表';

-- =========================================================
-- 8. 单个柜位表
-- =========================================================
CREATE TABLE cabinet (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
    cabinet_group_id BIGINT NOT NULL COMMENT '所属柜组ID',
    cabinet_code VARCHAR(50) NOT NULL UNIQUE COMMENT '柜位编码，例如1129.1',
    cabinet_name VARCHAR(100) NOT NULL COMMENT '柜位名称，例如YH1（A/B）',
    seq_no INT NOT NULL COMMENT '柜位顺序',
    enabled TINYINT NOT NULL DEFAULT 1 COMMENT '是否启用：1启用，0停用',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    CONSTRAINT fk_cabinet_group FOREIGN KEY (cabinet_group_id) REFERENCES cabinet_group(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='柜位表';

-- =========================================================
-- 9. 批次表：系统主要输入表
-- =========================================================
CREATE TABLE production_batch (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
    batch_no VARCHAR(100) NOT NULL UNIQUE COMMENT '批次号',
    quantity_kg DECIMAL(10,2) NOT NULL COMMENT '批次数量kg',
    brand_name VARCHAR(100) NOT NULL COMMENT '牌号',
    route_mode ENUM('A_ONLY', 'B_ONLY', 'AB_ALLOWED', 'CUSTOM') NOT NULL DEFAULT 'AB_ALLOWED' COMMENT '线路模式',
    status ENUM('NEW', 'SCHEDULING', 'SCHEDULED', 'FINISHED') NOT NULL DEFAULT 'NEW' COMMENT '批次状态',
    remark VARCHAR(255) NULL COMMENT '备注',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='批次信息表';

-- =========================================================
-- 10. 批次可用线路片段表
-- =========================================================
CREATE TABLE batch_allowed_route_segment (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
    batch_id BIGINT NOT NULL COMMENT '批次ID',
    line_id BIGINT NOT NULL COMMENT '允许使用的线路ID',
    start_route_id BIGINT NULL COMMENT '允许片段起点路线ID，空表示线路起点',
    end_route_id BIGINT NULL COMMENT '允许片段终点路线ID，空表示线路终点',
    remark VARCHAR(255) NULL COMMENT '备注',
    CONSTRAINT fk_batch_segment_batch FOREIGN KEY (batch_id) REFERENCES production_batch(id),
    CONSTRAINT fk_batch_segment_line FOREIGN KEY (line_id) REFERENCES production_line(id),
    CONSTRAINT fk_batch_segment_start FOREIGN KEY (start_route_id) REFERENCES line_process_route(id),
    CONSTRAINT fk_batch_segment_end FOREIGN KEY (end_route_id) REFERENCES line_process_route(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='批次可用线路片段表';

-- =========================================================
-- 11. 批次-柜子限制表
-- =========================================================
CREATE TABLE batch_cabinet_rule (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
    batch_id BIGINT NOT NULL COMMENT '批次ID',
    cabinet_type_id BIGINT NOT NULL COMMENT '柜位类型ID',
    required TINYINT NOT NULL DEFAULT 1 COMMENT '是否需要该类柜：1是，0否',
    min_stay_min INT NOT NULL COMMENT '最小停留时间min',
    standard_stay_min INT NOT NULL COMMENT '标准停留时间min',
    max_stay_min INT NOT NULL COMMENT '最大停留时间min',
    allow_early_out TINYINT NOT NULL DEFAULT 0 COMMENT '是否允许提前出柜：1是，0否',
    time_start_point VARCHAR(50) NOT NULL DEFAULT '入柜完成时' COMMENT '时间计算起点',
    time_end_point VARCHAR(50) NOT NULL DEFAULT '开始出柜时' COMMENT '时间计算终点',
    UNIQUE KEY uk_batch_cabinet_rule (batch_id, cabinet_type_id),
    CONSTRAINT fk_batch_cabinet_rule_batch FOREIGN KEY (batch_id) REFERENCES production_batch(id),
    CONSTRAINT fk_batch_cabinet_rule_type FOREIGN KEY (cabinet_type_id) REFERENCES cabinet_type(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='批次-柜子限制表';

-- =========================================================
-- 12. 排班方案表
-- =========================================================
CREATE TABLE schedule_plan (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
    plan_name VARCHAR(100) NOT NULL COMMENT '排班方案名称',
    plan_start_time DATETIME NULL COMMENT '计划开始时间',
    status ENUM('DRAFT', 'SCHEDULING', 'GENERATED', 'CONFIRMED') NOT NULL DEFAULT 'DRAFT' COMMENT '方案状态',
    plan_end_time DATETIME NULL COMMENT '计划结束时间',
    objective_value DECIMAL(20,4) NULL COMMENT 'OR-Tools目标值',
    solver_status VARCHAR(30) NULL COMMENT '求解器状态',
    solve_time_millis BIGINT NULL COMMENT '求解耗时ms',
    remark VARCHAR(255) NULL COMMENT '备注',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='排班方案表';

-- =========================================================
-- 13. 排班任务表：甘特图主要读取这张表
-- =========================================================
CREATE TABLE schedule_task (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
    plan_id BIGINT NOT NULL COMMENT '排班方案ID',
    batch_id BIGINT NOT NULL COMMENT '批次ID',
    line_id BIGINT NULL COMMENT '线路ID',
    line_code VARCHAR(20) NULL COMMENT '线路编码冗余字段',
    route_id BIGINT NULL COMMENT '线路工艺路线ID',
    cabinet_id BIGINT NULL COMMENT '柜位ID',
    cabinet_code VARCHAR(50) NULL COMMENT '柜位编码冗余字段',
    task_type ENUM('PROCESS', 'IN_CABINET', 'STAY_CABINET', 'OUT_CABINET', 'CLEAR_CABINET', 'FEED') NOT NULL COMMENT '任务类型',
    task_name VARCHAR(100) NOT NULL COMMENT '任务名称',
    resource_key VARCHAR(120) NULL COMMENT '资源Key，例如 PROCESS:A:切片、CABINET:1129.1、FEEDER:4254.1',
    quantity_kg DECIMAL(10,2) NOT NULL COMMENT '处理数量kg',
    start_time DATETIME NOT NULL COMMENT '开始时间',
    end_time DATETIME NOT NULL COMMENT '结束时间',
    duration_min INT NOT NULL COMMENT '持续时间min',
    seq_no INT NOT NULL DEFAULT 0 COMMENT '任务顺序号',
    task_status ENUM('PLANNED', 'RUNNING', 'FINISHED') NOT NULL DEFAULT 'PLANNED' COMMENT '任务状态',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    CONSTRAINT fk_task_plan FOREIGN KEY (plan_id) REFERENCES schedule_plan(id),
    CONSTRAINT fk_task_batch FOREIGN KEY (batch_id) REFERENCES production_batch(id),
    CONSTRAINT fk_task_line FOREIGN KEY (line_id) REFERENCES production_line(id),
    CONSTRAINT fk_task_route FOREIGN KEY (route_id) REFERENCES line_process_route(id),
    CONSTRAINT fk_task_cabinet FOREIGN KEY (cabinet_id) REFERENCES cabinet(id),
    INDEX idx_task_plan_time (plan_id, start_time, end_time),
    INDEX idx_task_batch (batch_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='排班任务表';

-- =========================================================
-- 14. 柜位占用表
-- =========================================================
CREATE TABLE cabinet_occupancy (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
    plan_id BIGINT NOT NULL COMMENT '排班方案ID',
    batch_id BIGINT NOT NULL COMMENT '批次ID',
    cabinet_id BIGINT NOT NULL COMMENT '柜位ID',
    cabinet_group_id BIGINT NOT NULL COMMENT '柜组ID',
    cabinet_type_id BIGINT NOT NULL COMMENT '柜位类型ID',
    quantity_kg DECIMAL(10,2) NOT NULL COMMENT '占用数量kg',
    in_start_time DATETIME NOT NULL COMMENT '开始入柜时间',
    in_finish_time DATETIME NOT NULL COMMENT '入柜完成时间',
    min_out_time DATETIME NULL COMMENT '最早允许出柜时间',
    standard_out_time DATETIME NULL COMMENT '标准出柜时间',
    max_out_time DATETIME NULL COMMENT '最晚出柜时间',
    out_start_time DATETIME NULL COMMENT '开始出柜时间',
    out_finish_time DATETIME NULL COMMENT '出柜/供丝完成时间',
    release_time DATETIME NULL COMMENT '清柜完成后的柜位释放时间',
    status ENUM('OCCUPYING', 'RELEASED') NOT NULL DEFAULT 'OCCUPYING' COMMENT '占用状态',
    CONSTRAINT fk_occ_plan FOREIGN KEY (plan_id) REFERENCES schedule_plan(id),
    CONSTRAINT fk_occ_batch FOREIGN KEY (batch_id) REFERENCES production_batch(id),
    CONSTRAINT fk_occ_cabinet FOREIGN KEY (cabinet_id) REFERENCES cabinet(id),
    CONSTRAINT fk_occ_group FOREIGN KEY (cabinet_group_id) REFERENCES cabinet_group(id),
    CONSTRAINT fk_occ_type FOREIGN KEY (cabinet_type_id) REFERENCES cabinet_type(id),
    INDEX idx_occ_cabinet_time (cabinet_id, in_start_time, release_time),
    INDEX idx_occ_group_time (cabinet_group_id, in_start_time, release_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='柜位占用表';

-- =========================================================
-- 初始化基础数据
-- =========================================================

-- 生产线
INSERT INTO production_line (line_code, line_name) VALUES
('A', 'A线'),
('B', 'B线');

-- 工序
INSERT INTO process_step (step_code, step_name, step_type) VALUES
('SLICING', '切片', 'OPERATION'),
('VACUUM_MOISTURE', '真空回潮', 'OPERATION'),
('LOOSE_MOISTURE', '松散回潮', 'OPERATION'),
('SHAPE_SORTING', '片型整理', 'OPERATION'),
('LEAF_IMPURITY_REMOVAL', '烟叶除杂', 'OPERATION'),
('PREMIX_CABINET_NODE', '预配贮叶（预混柜）', 'CABINET'),
('FEEDING_FLAVORING_LEAF', '润叶加料', 'OPERATION'),
('LEAF_STORAGE_CABINET_NODE', '贮叶（储叶柜）', 'CABINET'),
('LEAF_CUTTING', '切叶丝', 'OPERATION'),
('DRYING', 'SIROX+滚筒薄板烘丝', 'OPERATION'),
('WIND_SELECTION', '叶丝风选', 'OPERATION'),
('BLENDING', '掺配', 'OPERATION'),
('FLAVORING', '加香', 'OPERATION'),
('SILK_STORAGE_CABINET_NODE', '贮丝（贮丝柜）', 'CABINET'),
('FEEDER', '喂丝机', 'RESOURCE');

-- 柜位类型
INSERT INTO cabinet_type (
    type_code,
    type_name,
    predecessor_step_id,
    successor_step_id,
    remark
) VALUES
(
    'PREMIX',
    '预混柜',
    (SELECT id FROM process_step WHERE step_code = 'LEAF_IMPURITY_REMOVAL'),
    (SELECT id FROM process_step WHERE step_code = 'FEEDING_FLAVORING_LEAF'),
    '前置烟叶除杂，后续润叶加料'
),
(
    'LEAF_STORAGE',
    '储叶柜',
    (SELECT id FROM process_step WHERE step_code = 'FEEDING_FLAVORING_LEAF'),
    (SELECT id FROM process_step WHERE step_code = 'LEAF_CUTTING'),
    '前置润叶加料，后续切叶丝'
),
(
    'SILK_STORAGE',
    '贮丝柜',
    (SELECT id FROM process_step WHERE step_code = 'FLAVORING'),
    (SELECT id FROM process_step WHERE step_code = 'FEEDER'),
    '前置加香，后续喂丝机'
);

-- A线工艺路线
INSERT INTO line_process_route (
    line_id, seq_no, step_id, cabinet_type_id, capacity_kg_per_hour, capacity_desc
) VALUES
((SELECT id FROM production_line WHERE line_code='A'), 1,  (SELECT id FROM process_step WHERE step_code='SLICING'), NULL, 4000, '4000 kg/h'),
((SELECT id FROM production_line WHERE line_code='A'), 2,  (SELECT id FROM process_step WHERE step_code='LOOSE_MOISTURE'), NULL, 4000, '4000 kg/h'),
((SELECT id FROM production_line WHERE line_code='A'), 3,  (SELECT id FROM process_step WHERE step_code='LEAF_IMPURITY_REMOVAL'), NULL, 4000, '4000 kg/h'),
((SELECT id FROM production_line WHERE line_code='A'), 4,  (SELECT id FROM process_step WHERE step_code='PREMIX_CABINET_NODE'), (SELECT id FROM cabinet_type WHERE type_code='PREMIX'), NULL, '预混柜'),
((SELECT id FROM production_line WHERE line_code='A'), 5,  (SELECT id FROM process_step WHERE step_code='FEEDING_FLAVORING_LEAF'), NULL, 4000, '4000 kg/h'),
((SELECT id FROM production_line WHERE line_code='A'), 6,  (SELECT id FROM process_step WHERE step_code='LEAF_STORAGE_CABINET_NODE'), (SELECT id FROM cabinet_type WHERE type_code='LEAF_STORAGE'), NULL, '储叶柜'),
((SELECT id FROM production_line WHERE line_code='A'), 7,  (SELECT id FROM process_step WHERE step_code='LEAF_CUTTING'), NULL, 4800, '4800 kg/h'),
((SELECT id FROM production_line WHERE line_code='A'), 8,  (SELECT id FROM process_step WHERE step_code='DRYING'), NULL, 3000, '3000 kg/h'),
((SELECT id FROM production_line WHERE line_code='A'), 9,  (SELECT id FROM process_step WHERE step_code='WIND_SELECTION'), NULL, 3000, '3000 kg/h'),
((SELECT id FROM production_line WHERE line_code='A'), 10, (SELECT id FROM process_step WHERE step_code='BLENDING'), NULL, 4500, '按段能力 4500 kg/h'),
((SELECT id FROM production_line WHERE line_code='A'), 11, (SELECT id FROM process_step WHERE step_code='FLAVORING'), NULL, 4500, '4500 kg/h'),
((SELECT id FROM production_line WHERE line_code='A'), 12, (SELECT id FROM process_step WHERE step_code='SILK_STORAGE_CABINET_NODE'), (SELECT id FROM cabinet_type WHERE type_code='SILK_STORAGE'), NULL, '贮丝柜');

-- B线工艺路线
INSERT INTO line_process_route (
    line_id, seq_no, step_id, cabinet_type_id, capacity_kg_per_hour, capacity_desc
) VALUES
((SELECT id FROM production_line WHERE line_code='B'), 1,  (SELECT id FROM process_step WHERE step_code='VACUUM_MOISTURE'), NULL, 2400, '2400 kg/h'),
((SELECT id FROM production_line WHERE line_code='B'), 2,  (SELECT id FROM process_step WHERE step_code='LOOSE_MOISTURE'), NULL, 4000, '4000 kg/h'),
((SELECT id FROM production_line WHERE line_code='B'), 3,  (SELECT id FROM process_step WHERE step_code='SHAPE_SORTING'), NULL, 4000, '4000 kg/h'),
((SELECT id FROM production_line WHERE line_code='B'), 4,  (SELECT id FROM process_step WHERE step_code='LEAF_IMPURITY_REMOVAL'), NULL, 4000, '4000 kg/h'),
((SELECT id FROM production_line WHERE line_code='B'), 5,  (SELECT id FROM process_step WHERE step_code='PREMIX_CABINET_NODE'), (SELECT id FROM cabinet_type WHERE type_code='PREMIX'), NULL, '预混柜'),
((SELECT id FROM production_line WHERE line_code='B'), 6,  (SELECT id FROM process_step WHERE step_code='FEEDING_FLAVORING_LEAF'), NULL, 4000, '4000 kg/h'),
((SELECT id FROM production_line WHERE line_code='B'), 7,  (SELECT id FROM process_step WHERE step_code='LEAF_STORAGE_CABINET_NODE'), (SELECT id FROM cabinet_type WHERE type_code='LEAF_STORAGE'), NULL, '储叶柜'),
((SELECT id FROM production_line WHERE line_code='B'), 8,  (SELECT id FROM process_step WHERE step_code='LEAF_CUTTING'), NULL, 3000, '3000 kg/h'),
((SELECT id FROM production_line WHERE line_code='B'), 9,  (SELECT id FROM process_step WHERE step_code='DRYING'), NULL, 3000, '3000 kg/h'),
((SELECT id FROM production_line WHERE line_code='B'), 10, (SELECT id FROM process_step WHERE step_code='WIND_SELECTION'), NULL, 3000, '3000 kg/h'),
((SELECT id FROM production_line WHERE line_code='B'), 11, (SELECT id FROM process_step WHERE step_code='BLENDING'), NULL, 4500, '按段能力 4500 kg/h'),
((SELECT id FROM production_line WHERE line_code='B'), 12, (SELECT id FROM process_step WHERE step_code='FLAVORING'), NULL, 4500, '4500 kg/h'),
((SELECT id FROM production_line WHERE line_code='B'), 13, (SELECT id FROM process_step WHERE step_code='SILK_STORAGE_CABINET_NODE'), (SELECT id FROM cabinet_type WHERE type_code='SILK_STORAGE'), NULL, '贮丝柜');

-- 柜组
INSERT INTO cabinet_group (
    group_code, cabinet_type_id, fixed_output_line_id,
    capacity_kg, single_batch_per_cabinet, allow_split, allow_multi_batch_in_group,
    direction_lock_enabled, direction_lock_trigger, direction_unlock_condition,
    in_speed_kg_min, out_speed_kg_min, feeder_speed_kg_min,
    clear_time_min, need_cleaning, can_supply_feeder, enabled, remark
) VALUES
-- 预混柜
('1129', (SELECT id FROM cabinet_type WHERE type_code='PREMIX'), (SELECT id FROM production_line WHERE line_code='A'),
 8000, 1, 0, 1, 1, 'OUT_START', 'BATCH_FINISHED', 66, 70, NULL, 10, 0, 0, 1, '预混柜1129，固定出A线'),

('2177', (SELECT id FROM cabinet_type WHERE type_code='PREMIX'), (SELECT id FROM production_line WHERE line_code='B'),
 8000, 1, 0, 1, 1, 'OUT_START', 'BATCH_FINISHED', 66, 70, NULL, 10, 0, 0, 1, '预混柜2177，固定出B线'),

-- 储叶柜
('1222', (SELECT id FROM cabinet_type WHERE type_code='LEAF_STORAGE'), NULL,
 8000, 1, 0, 1, 1, 'OUT_START', 'GROUP_EMPTY', 70, 55, NULL, 10, 0, 0, 1, '储叶柜1222，可出A/B线，参与方向锁定'),

('2221', (SELECT id FROM cabinet_type WHERE type_code='LEAF_STORAGE'), NULL,
 8000, 1, 0, 1, 1, 'OUT_START', 'GROUP_EMPTY', 70, 55, NULL, 10, 0, 0, 1, '储叶柜2221，可出A/B线，参与方向锁定'),

-- 贮丝柜
('4254', (SELECT id FROM cabinet_type WHERE type_code='SILK_STORAGE'), NULL,
 10000, 1, 0, 0, 0, 'NONE', 'NONE', 55, 50, 46, 10, 0, 1, 1, '贮丝柜4254，YS1至YS6'),

('4250', (SELECT id FROM cabinet_type WHERE type_code='SILK_STORAGE'), NULL,
 10000, 1, 0, 0, 0, 'NONE', 'NONE', 55, 50, 46, 10, 0, 1, 1, '贮丝柜4250，YS7至YS12'),

('4142', (SELECT id FROM cabinet_type WHERE type_code='SILK_STORAGE'), NULL,
 10000, 1, 0, 1, 0, 'NONE', 'NONE', 55, 50, 46, 10, 0, 1, 1, '贮丝柜4142，YS13至YS20，对顶柜组');

-- 柜组可进入线路
INSERT INTO cabinet_group_entry_line (cabinet_group_id, line_id) VALUES
-- 1129：A/B均可进入
((SELECT id FROM cabinet_group WHERE group_code='1129'), (SELECT id FROM production_line WHERE line_code='A')),
((SELECT id FROM cabinet_group WHERE group_code='1129'), (SELECT id FROM production_line WHERE line_code='B')),

-- 2177：B可进入
((SELECT id FROM cabinet_group WHERE group_code='2177'), (SELECT id FROM production_line WHERE line_code='B')),

-- 1222：A/B均可进入
((SELECT id FROM cabinet_group WHERE group_code='1222'), (SELECT id FROM production_line WHERE line_code='A')),
((SELECT id FROM cabinet_group WHERE group_code='1222'), (SELECT id FROM production_line WHERE line_code='B')),

-- 2221：A/B均可进入
((SELECT id FROM cabinet_group WHERE group_code='2221'), (SELECT id FROM production_line WHERE line_code='A')),
((SELECT id FROM cabinet_group WHERE group_code='2221'), (SELECT id FROM production_line WHERE line_code='B')),

-- 贮丝柜：A/B均可进入
((SELECT id FROM cabinet_group WHERE group_code='4254'), (SELECT id FROM production_line WHERE line_code='A')),
((SELECT id FROM cabinet_group WHERE group_code='4254'), (SELECT id FROM production_line WHERE line_code='B')),
((SELECT id FROM cabinet_group WHERE group_code='4250'), (SELECT id FROM production_line WHERE line_code='A')),
((SELECT id FROM cabinet_group WHERE group_code='4250'), (SELECT id FROM production_line WHERE line_code='B')),
((SELECT id FROM cabinet_group WHERE group_code='4142'), (SELECT id FROM production_line WHERE line_code='A')),
((SELECT id FROM cabinet_group WHERE group_code='4142'), (SELECT id FROM production_line WHERE line_code='B'));

-- 柜组可出线路
INSERT INTO cabinet_group_exit_line (cabinet_group_id, line_id) VALUES
-- 预混柜固定出线
((SELECT id FROM cabinet_group WHERE group_code='1129'), (SELECT id FROM production_line WHERE line_code='A')),
((SELECT id FROM cabinet_group WHERE group_code='2177'), (SELECT id FROM production_line WHERE line_code='B')),

-- 储叶柜可出A/B线
((SELECT id FROM cabinet_group WHERE group_code='1222'), (SELECT id FROM production_line WHERE line_code='A')),
((SELECT id FROM cabinet_group WHERE group_code='1222'), (SELECT id FROM production_line WHERE line_code='B')),
((SELECT id FROM cabinet_group WHERE group_code='2221'), (SELECT id FROM production_line WHERE line_code='A')),
((SELECT id FROM cabinet_group WHERE group_code='2221'), (SELECT id FROM production_line WHERE line_code='B'));

-- 单个柜位
INSERT INTO cabinet (cabinet_group_id, cabinet_code, cabinet_name, seq_no) VALUES
-- 预混柜1129
((SELECT id FROM cabinet_group WHERE group_code='1129'), '1129.1', 'YH1（A/B）', 1),
((SELECT id FROM cabinet_group WHERE group_code='1129'), '1129.2', 'YH2（A/B）', 2),

-- 预混柜2177
((SELECT id FROM cabinet_group WHERE group_code='2177'), '2177.1', 'YH3（A/B）', 1),
((SELECT id FROM cabinet_group WHERE group_code='2177'), '2177.2', 'YH4（A/B）', 2),

-- 储叶柜1222
((SELECT id FROM cabinet_group WHERE group_code='1222'), '1222.1', 'YP1（A/B）', 1),
((SELECT id FROM cabinet_group WHERE group_code='1222'), '1222.2', 'YP2（A/B）', 2),
((SELECT id FROM cabinet_group WHERE group_code='1222'), '1222.3', 'YP3（A/B）', 3),

-- 储叶柜2221
((SELECT id FROM cabinet_group WHERE group_code='2221'), '2221.1', 'YP4（A/B）', 1),
((SELECT id FROM cabinet_group WHERE group_code='2221'), '2221.2', 'YP5（A/B）', 2),
((SELECT id FROM cabinet_group WHERE group_code='2221'), '2221.3', 'YP6（A/B）', 3),

-- 贮丝柜4254
((SELECT id FROM cabinet_group WHERE group_code='4254'), '4254.1', 'YS1', 1),
((SELECT id FROM cabinet_group WHERE group_code='4254'), '4254.2', 'YS2', 2),
((SELECT id FROM cabinet_group WHERE group_code='4254'), '4254.3', 'YS3', 3),
((SELECT id FROM cabinet_group WHERE group_code='4254'), '4254.4', 'YS4', 4),
((SELECT id FROM cabinet_group WHERE group_code='4254'), '4254.5', 'YS5', 5),
((SELECT id FROM cabinet_group WHERE group_code='4254'), '4254.6', 'YS6', 6),

-- 贮丝柜4250
((SELECT id FROM cabinet_group WHERE group_code='4250'), '4250.1', 'YS7', 1),
((SELECT id FROM cabinet_group WHERE group_code='4250'), '4250.2', 'YS8', 2),
((SELECT id FROM cabinet_group WHERE group_code='4250'), '4250.3', 'YS9', 3),
((SELECT id FROM cabinet_group WHERE group_code='4250'), '4250.4', 'YS10', 4),
((SELECT id FROM cabinet_group WHERE group_code='4250'), '4250.5', 'YS11', 5),
((SELECT id FROM cabinet_group WHERE group_code='4250'), '4250.6', 'YS12', 6),

-- 贮丝柜4142：按4个逻辑对顶柜组建模
((SELECT id FROM cabinet_group WHERE group_code='4142'), '4142.1', 'YS13/YS14', 1),
((SELECT id FROM cabinet_group WHERE group_code='4142'), '4142.2', 'YS15/YS16', 2),
((SELECT id FROM cabinet_group WHERE group_code='4142'), '4142.3', 'YS17/YS18', 3),
((SELECT id FROM cabinet_group WHERE group_code='4142'), '4142.4', 'YS19/YS20', 4);

-- =========================================================
-- 批次初始化数据
-- =========================================================

-- 三个测试批次：A线、B线、AB都可用
INSERT INTO production_batch (
    batch_no, quantity_kg, brand_name, route_mode, remark
) VALUES
('CQ2604JJ9200-001', 8000, '云烟', 'A_ONLY', '测试批次：仅允许走A线'),
('CQ2604JJ9200-002', 8000, '云烟', 'B_ONLY', '测试批次：仅允许走B线'),
('CQ2604JJ9200-003', 8000, '云烟', 'AB_ALLOWED', '测试批次：A/B线均可用');

-- 批次可用线路
INSERT INTO batch_allowed_route_segment (
    batch_id, line_id, start_route_id, end_route_id, remark
) VALUES
((SELECT id FROM production_batch WHERE batch_no='CQ2604JJ9200-001'),
 (SELECT id FROM production_line WHERE line_code='A'),
 NULL, NULL, '整条A线可用'),

((SELECT id FROM production_batch WHERE batch_no='CQ2604JJ9200-002'),
 (SELECT id FROM production_line WHERE line_code='B'),
 NULL, NULL, '整条B线可用'),

((SELECT id FROM production_batch WHERE batch_no='CQ2604JJ9200-003'),
 (SELECT id FROM production_line WHERE line_code='A'),
 NULL, NULL, '整条A线可用'),

((SELECT id FROM production_batch WHERE batch_no='CQ2604JJ9200-003'),
 (SELECT id FROM production_line WHERE line_code='B'),
 NULL, NULL, '整条B线可用');

-- 每个批次默认都需要三类柜：预混柜、储叶柜、贮丝柜
INSERT INTO batch_cabinet_rule (
    batch_id,
    cabinet_type_id,
    required,
    min_stay_min,
    standard_stay_min,
    max_stay_min,
    allow_early_out,
    time_start_point,
    time_end_point
)
SELECT
    b.id,
    ct.id,
    1,
    60,
    90,
    120,
    0,
    '入柜完成时',
    '开始出柜时'
FROM production_batch b
JOIN cabinet_type ct
WHERE ct.type_code IN ('PREMIX', 'LEAF_STORAGE', 'SILK_STORAGE');

-- =========================================================
-- End of Script
-- =========================================================
UPDATE cabinet_group
SET allow_multi_batch_in_group = 1
WHERE enabled = 1;
