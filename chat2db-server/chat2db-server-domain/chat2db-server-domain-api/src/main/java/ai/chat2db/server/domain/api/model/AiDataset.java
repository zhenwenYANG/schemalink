package ai.chat2db.server.domain.api.model;

import java.io.Serializable;
import java.util.Date;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

/**
 * AI数据集
 *
 * @author chat2db
 * @since 2024-01-01
 */
@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class AiDataset implements Serializable {

    private static final long serialVersionUID = 1L;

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
     * 是否被删除,y表示删除,n表示未删除
     */
    private String deleted;

    /**
     * 关联的表名列表
     */
    private List<String> tableNames;

    /**
     * 表数量
     */
    private Integer tableCount;
}
