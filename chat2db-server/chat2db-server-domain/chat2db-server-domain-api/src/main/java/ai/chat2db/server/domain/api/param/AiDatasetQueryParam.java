package ai.chat2db.server.domain.api.param;

import ai.chat2db.server.tools.base.wrapper.param.PageQueryParam;
import lombok.Data;

/**
 * AI数据集查询参数
 *
 * @author chat2db
 * @since 2024-01-01
 */
@Data
public class AiDatasetQueryParam extends PageQueryParam {

    /**
     * 数据集名称(模糊查询)
     */
    private String name;

    /**
     * 数据源连接ID
     */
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
}
