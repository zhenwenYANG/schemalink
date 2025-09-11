CREATE TABLE IF NOT EXISTS `table_custom_comment` (
    `id` bigint(20) unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    `gmt_create` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `gmt_modified` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
    `data_source_id` bigint(20) unsigned NOT NULL COMMENT '数据源连接ID',
    `database_name` varchar(255) NOT NULL COMMENT 'db名称',
    `schema_name` varchar(255) DEFAULT NULL COMMENT 'schema名称',
    `table_name` varchar(255) NOT NULL COMMENT 'table名称',
    `custom_comment` varchar(255) DEFAULT NULL COMMENT '自定义注释',
    PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='表自定义注释';

CREATE TABLE IF NOT EXISTS `column_custom_comment` (
    `id` bigint(20) unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    `gmt_create` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `gmt_modified` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
    `data_source_id` bigint(20) unsigned NOT NULL COMMENT '数据源连接ID',
    `database_name` varchar(255) NOT NULL COMMENT 'db名称',
    `schema_name` varchar(255) DEFAULT NULL COMMENT 'schema名称',
    `table_name` varchar(255) NOT NULL COMMENT 'table名称',
    `column_name` varchar(255) NOT NULL COMMENT '列名称',
    `custom_comment` varchar(255) DEFAULT NULL COMMENT '自定义注释',
    PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='列自定义注释';


