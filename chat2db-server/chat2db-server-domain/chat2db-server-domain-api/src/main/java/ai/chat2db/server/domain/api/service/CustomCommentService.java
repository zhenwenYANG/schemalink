package ai.chat2db.server.domain.api.service;

import ai.chat2db.server.tools.base.wrapper.result.ActionResult;
import ai.chat2db.server.tools.base.wrapper.result.DataResult;

public interface CustomCommentService {

    ActionResult saveTableComment(Long dataSourceId, String databaseName, String schemaName, String tableName, String customComment);

    DataResult<String> getTableComment(Long dataSourceId, String databaseName, String schemaName, String tableName);

    ActionResult saveColumnComment(Long dataSourceId, String databaseName, String schemaName, String tableName, String columnName, String customComment);

    DataResult<String> getColumnComment(Long dataSourceId, String databaseName, String schemaName, String tableName, String columnName);

    java.util.List<ai.chat2db.server.domain.api.model.TableCustomComment> listTableComments(Long dataSourceId, String databaseName, String schemaName);
}


