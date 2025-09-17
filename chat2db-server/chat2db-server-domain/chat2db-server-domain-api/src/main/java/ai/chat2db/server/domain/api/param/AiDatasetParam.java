package ai.chat2db.server.domain.api.param;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * AI数据集参数
 *
 * @author chat2db
 * @since 2024-01-01
 */
@Data
public class AiDatasetParam {

    /**
     * 主键
     */
    private Long id;

    /**
     * 数据集名称
     */
    @NotBlank
    private String name;

    /**
     * 数据集描述
     */
    private String description;

    /**
     * 数据源连接ID
     */
    @NotNull
    private Long dataSourceId;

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
}
