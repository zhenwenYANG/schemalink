package ai.chat2db.server.domain.core.impl;

import ai.chat2db.server.domain.api.model.AiDataset;
import ai.chat2db.server.domain.api.param.AiDatasetParam;
import ai.chat2db.server.domain.api.param.AiDatasetQueryParam;
import ai.chat2db.server.domain.api.service.AiDatasetService;
import ai.chat2db.server.domain.core.converter.AiDatasetConverter;
import ai.chat2db.server.domain.repository.Dbutils;
import ai.chat2db.server.domain.repository.entity.AiDatasetDO;
import ai.chat2db.server.domain.repository.entity.AiDatasetTableDO;
import ai.chat2db.server.domain.repository.mapper.AiDatasetMapper;
import ai.chat2db.server.domain.repository.mapper.AiDatasetTableMapper;
import ai.chat2db.server.tools.base.wrapper.result.ActionResult;
import ai.chat2db.server.tools.base.wrapper.result.DataResult;
import ai.chat2db.server.tools.base.wrapper.result.ListResult;
import ai.chat2db.server.tools.base.wrapper.result.PageResult;
import ai.chat2db.server.tools.common.util.ContextUtils;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

/**
 * AI数据集服务实现
 *
 * @author chat2db
 * @since 2024-01-01
 */
@Service
public class AiDatasetServiceImpl implements AiDatasetService {

    @Autowired
    private AiDatasetConverter aiDatasetConverter;

    private AiDatasetMapper getDatasetMapper() {
        return Dbutils.getMapper(AiDatasetMapper.class);
    }

    private AiDatasetTableMapper getDatasetTableMapper() {
        return Dbutils.getMapper(AiDatasetTableMapper.class);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DataResult<Long> createAiDataset(AiDatasetParam param) {
        // 转换为DO对象
        AiDatasetDO datasetDO = aiDatasetConverter.param2do(param);
        datasetDO.setUserId(ContextUtils.getUserId());
        datasetDO.setDeleted("n");
        datasetDO.setGmtCreate(new Date());
        datasetDO.setGmtModified(new Date());

        // 插入数据集记录
        getDatasetMapper().insert(datasetDO);

        // 插入关联的表记录
        if (!CollectionUtils.isEmpty(param.getTableNames())) {
            List<AiDatasetTableDO> tableDOList = param.getTableNames().stream()
                    .map(fullName -> {
                        AiDatasetTableDO tableDO = new AiDatasetTableDO();
                        tableDO.setDatasetId(datasetDO.getId());
                        // 期望格式: database.table
                        if (fullName != null && fullName.contains(".")) {
                            int idx = fullName.indexOf('.');
                            tableDO.setDatabaseName(fullName.substring(0, idx));
                            tableDO.setTableName(fullName.substring(idx + 1));
                        } else {
                            tableDO.setTableName(fullName);
                        }
                        tableDO.setUserId(ContextUtils.getUserId());
                        tableDO.setGmtCreate(new Date());
                        tableDO.setGmtModified(new Date());
                        return tableDO;
                    })
                    .collect(Collectors.toList());

            tableDOList.forEach(tableDO -> getDatasetTableMapper().insert(tableDO));
        }

        return DataResult.of(datasetDO.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ActionResult updateAiDataset(AiDatasetParam param) {
        if (param.getId() == null) {
            return ActionResult.fail("common.paramError", "数据集ID不能为空", "数据集ID不能为空");
        }

        // 更新数据集基本信息
        AiDatasetDO datasetDO = new AiDatasetDO();
        datasetDO.setId(param.getId());
        datasetDO.setName(param.getName());
        datasetDO.setDescription(param.getDescription());
        datasetDO.setGmtModified(new Date());

        getDatasetMapper().updateById(datasetDO);

        // 删除原有的表关联记录
        LambdaQueryWrapper<AiDatasetTableDO> deleteWrapper = new LambdaQueryWrapper<>();
        deleteWrapper.eq(AiDatasetTableDO::getDatasetId, param.getId());
        getDatasetTableMapper().delete(deleteWrapper);

        // 插入新的表关联记录
        if (!CollectionUtils.isEmpty(param.getTableNames())) {
            List<AiDatasetTableDO> tableDOList = param.getTableNames().stream()
                    .map(fullName -> {
                        AiDatasetTableDO tableDO = new AiDatasetTableDO();
                        tableDO.setDatasetId(param.getId());
                        if (fullName != null && fullName.contains(".")) {
                            int idx = fullName.indexOf('.');
                            tableDO.setDatabaseName(fullName.substring(0, idx));
                            tableDO.setTableName(fullName.substring(idx + 1));
                        } else {
                            tableDO.setTableName(fullName);
                        }
                        tableDO.setUserId(ContextUtils.getUserId());
                        tableDO.setGmtCreate(new Date());
                        tableDO.setGmtModified(new Date());
                        return tableDO;
                    })
                    .collect(Collectors.toList());

            tableDOList.forEach(tableDO -> getDatasetTableMapper().insert(tableDO));
        }

        return ActionResult.isSuccess();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ActionResult deleteAiDataset(Long id) {
        if (id == null) {
            return ActionResult.fail("common.paramError", "数据集ID不能为空", "数据集ID不能为空");
        }

        // 软删除数据集
        AiDatasetDO datasetDO = new AiDatasetDO();
        datasetDO.setId(id);
        datasetDO.setDeleted("y");
        datasetDO.setGmtModified(new Date());

        getDatasetMapper().updateById(datasetDO);

        // 删除关联的表记录
        LambdaQueryWrapper<AiDatasetTableDO> deleteWrapper = new LambdaQueryWrapper<>();
        deleteWrapper.eq(AiDatasetTableDO::getDatasetId, id);
        getDatasetTableMapper().delete(deleteWrapper);

        return ActionResult.isSuccess();
    }

    @Override
    public DataResult<AiDataset> findById(Long id) {
        if (id == null) {
            return DataResult.empty();
        }

        // 查询数据集基本信息
        AiDatasetDO datasetDO = getDatasetMapper().selectById(id);
        if (datasetDO == null || "y".equals(datasetDO.getDeleted())) {
            return DataResult.empty();
        }

        // 转换为模型对象
        AiDataset dataset = aiDatasetConverter.do2model(datasetDO);

        // 查询关联的表名
        LambdaQueryWrapper<AiDatasetTableDO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(AiDatasetTableDO::getDatasetId, id);
        List<AiDatasetTableDO> tableDOList = getDatasetTableMapper().selectList(queryWrapper);

        if (!CollectionUtils.isEmpty(tableDOList)) {
            List<String> tableNames = tableDOList.stream()
                    .map(t -> {
                        if (org.apache.commons.lang3.StringUtils.isNotBlank(t.getDatabaseName())) {
                            return t.getDatabaseName() + "." + t.getTableName();
                        }
                        return t.getTableName();
                    })
                    .collect(Collectors.toList());
            dataset.setTableNames(tableNames);
            dataset.setTableCount(tableNames.size());
        }

        return DataResult.of(dataset);
    }

    @Override
    public PageResult<AiDataset> queryPage(AiDatasetQueryParam param) {
        // 构建查询条件
        LambdaQueryWrapper<AiDatasetDO> queryWrapper = buildQueryWrapper(param);

        // 分页查询
        Page<AiDatasetDO> page = new Page<>(param.getPageNo(), param.getPageSize());
        IPage<AiDatasetDO> pageResult = getDatasetMapper().selectPage(page, queryWrapper);

        // 转换结果
        List<AiDataset> datasetList = pageResult.getRecords().stream()
                .map(datasetDO -> {
                    AiDataset dataset = aiDatasetConverter.do2model(datasetDO);
                    // 统计并组装名称
                    LambdaQueryWrapper<AiDatasetTableDO> tableWrapper = new LambdaQueryWrapper<>();
                    tableWrapper.eq(AiDatasetTableDO::getDatasetId, datasetDO.getId());
                    List<AiDatasetTableDO> tableDos = getDatasetTableMapper().selectList(tableWrapper);
                    dataset.setTableCount(tableDos.size());
                    List<String> names = tableDos.stream()
                            .map(t -> StringUtils.isNotBlank(t.getDatabaseName()) ? t.getDatabaseName()+"."+t.getTableName() : t.getTableName())
                            .collect(Collectors.toList());
                    dataset.setTableNames(names);
                    return dataset;
                })
                .collect(Collectors.toList());

        return PageResult.of(datasetList, pageResult.getTotal(), param);
    }

    @Override
    public ListResult<AiDataset> queryList(AiDatasetQueryParam param) {
        // 构建查询条件
        LambdaQueryWrapper<AiDatasetDO> queryWrapper = buildQueryWrapper(param);

        // 查询列表
        List<AiDatasetDO> datasetDOList = getDatasetMapper().selectList(queryWrapper);

        // 转换结果
        List<AiDataset> datasetList = datasetDOList.stream()
                .map(datasetDO -> {
                    AiDataset dataset = aiDatasetConverter.do2model(datasetDO);
                    // 统计并组装名称
                    LambdaQueryWrapper<AiDatasetTableDO> tableWrapper = new LambdaQueryWrapper<>();
                    tableWrapper.eq(AiDatasetTableDO::getDatasetId, datasetDO.getId());
                    List<AiDatasetTableDO> tableDos = getDatasetTableMapper().selectList(tableWrapper);
                    dataset.setTableCount(tableDos.size());
                    List<String> names = tableDos.stream()
                            .map(t -> StringUtils.isNotBlank(t.getDatabaseName()) ? t.getDatabaseName()+"."+t.getTableName() : t.getTableName())
                            .collect(Collectors.toList());
                    dataset.setTableNames(names);
                    return dataset;
                })
                .collect(Collectors.toList());

        return ListResult.of(datasetList);
    }

    @Override
    public ListResult<String> getTableNames(Long datasetId) {
        if (datasetId == null) {
            return ListResult.empty();
        }

        LambdaQueryWrapper<AiDatasetTableDO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(AiDatasetTableDO::getDatasetId, datasetId);
        List<AiDatasetTableDO> tableDOList = getDatasetTableMapper().selectList(queryWrapper);

        List<String> tableNames = tableDOList.stream()
                .map(tableDO -> {
                    // 返回完整的表名（包含数据库前缀），支持跨库数据集
                    if (StringUtils.isNotBlank(tableDO.getDatabaseName())) {
                        return tableDO.getDatabaseName() + "." + tableDO.getTableName();
                    } else {
                        return tableDO.getTableName();
                    }
                })
                .collect(Collectors.toList());

        return ListResult.of(tableNames);
    }

    /**
     * 构建查询条件
     */
    private LambdaQueryWrapper<AiDatasetDO> buildQueryWrapper(AiDatasetQueryParam param) {
        LambdaQueryWrapper<AiDatasetDO> queryWrapper = new LambdaQueryWrapper<>();

        queryWrapper.eq(AiDatasetDO::getDeleted, "n");

        if (param.getUserId() != null) {
            queryWrapper.eq(AiDatasetDO::getUserId, param.getUserId());
        } else {
            queryWrapper.eq(AiDatasetDO::getUserId, ContextUtils.getUserId());
        }

        if (StringUtils.isNotBlank(param.getName())) {
            queryWrapper.like(AiDatasetDO::getName, param.getName());
        }

        if (param.getDataSourceId() != null) {
            queryWrapper.eq(AiDatasetDO::getDataSourceId, param.getDataSourceId());
        }

        if (StringUtils.isNotBlank(param.getDatabaseName())) {
            queryWrapper.eq(AiDatasetDO::getDatabaseName, param.getDatabaseName());
        }

        if (StringUtils.isNotBlank(param.getSchemaName())) {
            queryWrapper.eq(AiDatasetDO::getSchemaName, param.getSchemaName());
        }

        queryWrapper.orderByDesc(AiDatasetDO::getGmtModified);

        return queryWrapper;
    }
}
