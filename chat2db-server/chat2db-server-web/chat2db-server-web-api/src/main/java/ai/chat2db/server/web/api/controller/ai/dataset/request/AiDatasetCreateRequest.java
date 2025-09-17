package ai.chat2db.server.web.api.controller.ai.dataset.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * AI数据集创建请求
 *
 * @author chat2db
 * @since 2024-01-01
 */
@Data
public class AiDatasetCreateRequest {

    /**
     * 数据集名称
     */
    @NotBlank(message = "数据集名称不能为空")
    private String name;

    /**
     * 数据集描述
     */
    private String description;

    /**
     * 数据源连接ID
     */
    @NotNull(message = "数据源ID不能为空")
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
     * 关联的表名列表
     */
    private List<String> tableNames;
}
