package ai.chat2db.server.domain.repository.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.util.Date;
import lombok.Getter;
import lombok.Setter;

/**
 * <p>
 * AI数据集表关联表
 * </p>
 *
 * @author chat2db
 * @since 2024-01-01
 */
@Getter
@Setter
@TableName("ai_dataset_table")
public class AiDatasetTableDO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
    @TableId(value = "id", type = IdType.AUTO)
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
     * 数据集ID
     */
    private Long datasetId;

    /**
     * 表名
     */
    private String tableName;

    /**
     * 所属数据库名称
     */
    @com.baomidou.mybatisplus.annotation.TableField("database_name")
    private String databaseName;

    /**
     * 用户ID
     */
    private Long userId;
}
