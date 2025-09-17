-- AI数据集相关表

-- AI数据集表
CREATE TABLE IF NOT EXISTS `ai_dataset` (
    `id` bigint(20) unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    `gmt_create` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `gmt_modified` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
    `name` varchar(128) NOT NULL COMMENT '数据集名称',
    `description` varchar(512) DEFAULT NULL COMMENT '数据集描述',
    `data_source_id` bigint(20) unsigned NOT NULL COMMENT '数据源连接ID',
    `database_name` varchar(256) DEFAULT NULL COMMENT 'db名称',
    `schema_name` varchar(256) DEFAULT NULL COMMENT 'schema名称',
    `user_id` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '用户ID',
    `deleted` varchar(10) DEFAULT 'n' COMMENT '是否被删除,y表示删除,n表示未删除',
    PRIMARY KEY (`id`),
    KEY `idx_ai_dataset_user_id` (`user_id`),
    KEY `idx_ai_dataset_data_source_id` (`data_source_id`)
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COMMENT='AI数据集表';

-- AI数据集表关联表
CREATE TABLE IF NOT EXISTS `ai_dataset_table` (
    `id` bigint(20) unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    `gmt_create` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `gmt_modified` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
    `dataset_id` bigint(20) unsigned NOT NULL COMMENT '数据集ID',
    `table_name` varchar(256) NOT NULL COMMENT '表名',
    `user_id` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '用户ID',
    PRIMARY KEY (`id`),
    KEY `idx_ai_dataset_table_dataset_id` (`dataset_id`),
    KEY `idx_ai_dataset_table_user_id` (`user_id`),
    CONSTRAINT `fk_ai_dataset_table_dataset_id` FOREIGN KEY (`dataset_id`) REFERENCES `ai_dataset` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COMMENT='AI数据集表关联表';
