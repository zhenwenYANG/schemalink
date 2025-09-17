package ai.chat2db.server.web.api.controller.ai.dataset.request;

import ai.chat2db.server.tools.base.wrapper.request.PageQueryRequest;
import lombok.Data;

/**
 * AI数据集查询请求
 *
 * @author chat2db
 * @since 2024-01-01
 */
@Data
public class AiDatasetQueryRequest extends PageQueryRequest {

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
}
