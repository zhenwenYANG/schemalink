package ai.chat2db.server.domain.api.model;

import lombok.Data;

@Data
public class TableCustomComment {
    private Long dataSourceId;
    private String databaseName;
    private String schemaName;
    private String tableName;
    private String customComment;
}


