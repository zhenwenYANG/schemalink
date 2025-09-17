package ai.chat2db.server.web.api.controller.ai.dataset.vo;

import lombok.Data;

import java.util.Date;
import java.util.List;

/**
 * AI数据集视图对象
 *
 * @author chat2db
 * @since 2024-01-01
 */
@Data
public class AiDatasetVO {

    /**
     * 主键
     */
    private Long id;

    /**
     * 创建时间
     */
    private Date gmtCreate;

    /**
     * 修改时间
     */
    private Date gmtModified;

    /**
     * 数据集名称
     */
    private String name;

    /**
     * 数据集描述
     */
    private String description;

    /**
     * 数据源连接ID
     */
    private Long dataSourceId;

    /**
     * 数据源名称
     */
    private String dataSourceName;

    /**
     * DB名称
     */
    private String databaseName;

    /**
     * schema名称
     */
    private String schemaName;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 关联的表名列表
     */
    private List<String> tableNames;

    /**
     * 表数量
     */
    private Integer tableCount;
}
