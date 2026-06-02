-- =============================================
-- AI Code Review 数据库初始化脚本
-- =============================================

-- 创建数据库
CREATE DATABASE IF NOT EXISTS `ai_code_review` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;

USE `ai_code_review`;

-- =============================================
-- 1. 审查记录表
-- =============================================
DROP TABLE IF EXISTS `review_record`;
CREATE TABLE `review_record` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `repo_url` VARCHAR(500) NOT NULL COMMENT '仓库地址',
    `pr_number` INT NOT NULL COMMENT 'PR 编号',
    `pr_title` VARCHAR(500) DEFAULT NULL COMMENT 'PR 标题',
    `task_id` VARCHAR(200) NOT NULL COMMENT '任务ID',
    `status` VARCHAR(50) NOT NULL DEFAULT 'pending' COMMENT '状态：pending/running/completed/failed',
    `result_json` LONGTEXT DEFAULT NULL COMMENT '审查结果JSON',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_repo_pr` (`repo_url`(191), `pr_number`),
    KEY `idx_task_id` (`task_id`),
    KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='审查记录表';

-- =============================================
-- 2. 仓库表
-- =============================================
DROP TABLE IF EXISTS `github_repo`;
CREATE TABLE `github_repo` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `repo_url` VARCHAR(500) NOT NULL COMMENT '仓库地址',
    `repo_name` VARCHAR(200) DEFAULT NULL COMMENT '仓库名称',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_repo_url` (`repo_url`(191))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='仓库表';
