package ai.chat2db.server.domain.core.impl;

import ai.chat2db.server.domain.api.service.CustomCommentService;
import ai.chat2db.server.domain.repository.Dbutils;
import ai.chat2db.server.domain.repository.entity.ColumnCustomCommentDO;
import ai.chat2db.server.domain.repository.entity.TableCustomCommentDO;
import ai.chat2db.server.domain.repository.mapper.ColumnCustomCommentMapper;
import ai.chat2db.server.domain.repository.mapper.TableCustomCommentMapper;
import ai.chat2db.server.tools.base.wrapper.result.ActionResult;
import ai.chat2db.server.tools.base.wrapper.result.DataResult;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

@Service
public class CustomCommentServiceImpl implements CustomCommentService {

    private TableCustomCommentMapper getTableCustomCommentMapper() {
        return Dbutils.getMapper(TableCustomCommentMapper.class);
    }

    private ColumnCustomCommentMapper getColumnCustomCommentMapper() {
        return Dbutils.getMapper(ColumnCustomCommentMapper.class);
    }

    @Override
    public ActionResult saveTableComment(Long dataSourceId, String databaseName, String schemaName, String tableName, String customComment) {
        LambdaQueryWrapper<TableCustomCommentDO> q = new LambdaQueryWrapper<>();
        q.eq(TableCustomCommentDO::getDataSourceId, dataSourceId)
            .eq(TableCustomCommentDO::getDatabaseName, databaseName)
            .eq(TableCustomCommentDO::getTableName, tableName);
        if (StringUtils.isNotBlank(schemaName)) {
            q.eq(TableCustomCommentDO::getSchemaName, schemaName);
        } else {
            q.isNull(TableCustomCommentDO::getSchemaName);
        }
        TableCustomCommentDO exist = getTableCustomCommentMapper().selectOne(q);
        if (exist == null) {
            TableCustomCommentDO rec = new TableCustomCommentDO();
            rec.setDataSourceId(dataSourceId);
            rec.setDatabaseName(databaseName);
            rec.setSchemaName(schemaName);
            rec.setTableName(tableName);
            rec.setCustomComment(customComment);
            getTableCustomCommentMapper().insert(rec);
        } else {
            exist.setCustomComment(customComment);
            getTableCustomCommentMapper().updateById(exist);
        }
        return ActionResult.isSuccess();
    }

    @Override
    public DataResult<String> getTableComment(Long dataSourceId, String databaseName, String schemaName, String tableName) {
        // 先按入参匹配
        LambdaQueryWrapper<TableCustomCommentDO> q = new LambdaQueryWrapper<>();
        q.eq(TableCustomCommentDO::getDataSourceId, dataSourceId)
            .eq(TableCustomCommentDO::getDatabaseName, databaseName)
            .eq(TableCustomCommentDO::getTableName, tableName);
        if (StringUtils.isNotBlank(schemaName)) {
            q.eq(TableCustomCommentDO::getSchemaName, schemaName);
        } else {
            q.isNull(TableCustomCommentDO::getSchemaName);
        }
        TableCustomCommentDO rec = getTableCustomCommentMapper().selectOne(q);
        if (rec == null && StringUtils.isBlank(schemaName)) {
            // 兜底：当 schema 为空时，再尝试以 databaseName 作为 schema 匹配（MySQL 常见场景）
            LambdaQueryWrapper<TableCustomCommentDO> q2 = new LambdaQueryWrapper<>();
            q2.eq(TableCustomCommentDO::getDataSourceId, dataSourceId)
                .eq(TableCustomCommentDO::getDatabaseName, databaseName)
                .eq(TableCustomCommentDO::getTableName, tableName)
                .eq(TableCustomCommentDO::getSchemaName, databaseName);
            rec = getTableCustomCommentMapper().selectOne(q2);
        }
        return DataResult.of(rec == null ? null : rec.getCustomComment());
    }

    @Override
    public ActionResult saveColumnComment(Long dataSourceId, String databaseName, String schemaName, String tableName, String columnName, String customComment) {
        LambdaQueryWrapper<ColumnCustomCommentDO> q = new LambdaQueryWrapper<>();
        q.eq(ColumnCustomCommentDO::getDataSourceId, dataSourceId)
            .eq(ColumnCustomCommentDO::getDatabaseName, databaseName)
            .eq(ColumnCustomCommentDO::getTableName, tableName)
            .eq(ColumnCustomCommentDO::getColumnName, columnName);
        if (StringUtils.isNotBlank(schemaName)) {
            q.eq(ColumnCustomCommentDO::getSchemaName, schemaName);
        } else {
            q.isNull(ColumnCustomCommentDO::getSchemaName);
        }
        ColumnCustomCommentDO exist = getColumnCustomCommentMapper().selectOne(q);
        if (exist == null) {
            ColumnCustomCommentDO rec = new ColumnCustomCommentDO();
            rec.setDataSourceId(dataSourceId);
            rec.setDatabaseName(databaseName);
            rec.setSchemaName(schemaName);
            rec.setTableName(tableName);
            rec.setColumnName(columnName);
            rec.setCustomComment(customComment);
            getColumnCustomCommentMapper().insert(rec);
        } else {
            exist.setCustomComment(customComment);
            getColumnCustomCommentMapper().updateById(exist);
        }
        return ActionResult.isSuccess();
    }

    @Override
    public DataResult<String> getColumnComment(Long dataSourceId, String databaseName, String schemaName, String tableName, String columnName) {
        LambdaQueryWrapper<ColumnCustomCommentDO> q = new LambdaQueryWrapper<>();
        q.eq(ColumnCustomCommentDO::getDataSourceId, dataSourceId)
            .eq(ColumnCustomCommentDO::getDatabaseName, databaseName)
            .eq(ColumnCustomCommentDO::getTableName, tableName)
            .eq(ColumnCustomCommentDO::getColumnName, columnName);
        if (StringUtils.isNotBlank(schemaName)) {
            q.eq(ColumnCustomCommentDO::getSchemaName, schemaName);
        } else {
            q.isNull(ColumnCustomCommentDO::getSchemaName);
        }
        ColumnCustomCommentDO rec = getColumnCustomCommentMapper().selectOne(q);
        if (rec == null && StringUtils.isBlank(schemaName)) {
            LambdaQueryWrapper<ColumnCustomCommentDO> q2 = new LambdaQueryWrapper<>();
            q2.eq(ColumnCustomCommentDO::getDataSourceId, dataSourceId)
                .eq(ColumnCustomCommentDO::getDatabaseName, databaseName)
                .eq(ColumnCustomCommentDO::getTableName, tableName)
                .eq(ColumnCustomCommentDO::getColumnName, columnName)
                .eq(ColumnCustomCommentDO::getSchemaName, databaseName);
            rec = getColumnCustomCommentMapper().selectOne(q2);
        }
        return DataResult.of(rec == null ? null : rec.getCustomComment());
    }

    @Override
    public java.util.List<ai.chat2db.server.domain.api.model.TableCustomComment> listTableComments(Long dataSourceId, String databaseName, String schemaName) {
        LambdaQueryWrapper<TableCustomCommentDO> q = new LambdaQueryWrapper<>();
        q.eq(TableCustomCommentDO::getDataSourceId, dataSourceId)
            .eq(TableCustomCommentDO::getDatabaseName, databaseName);
        if (StringUtils.isNotBlank(schemaName)) {
            q.eq(TableCustomCommentDO::getSchemaName, schemaName);
        }
        java.util.List<TableCustomCommentDO> list = getTableCustomCommentMapper().selectList(q);
        java.util.List<ai.chat2db.server.domain.api.model.TableCustomComment> out = new java.util.ArrayList<>();
        if (list != null) {
            for (TableCustomCommentDO e : list) {
                ai.chat2db.server.domain.api.model.TableCustomComment t = new ai.chat2db.server.domain.api.model.TableCustomComment();
                t.setDataSourceId(e.getDataSourceId());
                t.setDatabaseName(e.getDatabaseName());
                t.setSchemaName(e.getSchemaName());
                t.setTableName(e.getTableName());
                t.setCustomComment(e.getCustomComment());
                out.add(t);
            }
        }
        return out;
    }
}


