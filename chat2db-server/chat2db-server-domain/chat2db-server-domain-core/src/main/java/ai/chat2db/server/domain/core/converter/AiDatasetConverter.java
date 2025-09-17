package ai.chat2db.server.domain.core.converter;

import ai.chat2db.server.domain.api.model.AiDataset;
import ai.chat2db.server.domain.api.param.AiDatasetParam;
import ai.chat2db.server.domain.repository.entity.AiDatasetDO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/**
 * AI数据集转换器
 *
 * @author chat2db
 * @since 2024-01-01
 */
@Mapper(componentModel = "spring")
public abstract class AiDatasetConverter {

    /**
     * 参数转换为DO对象
     *
     * @param param 参数
     * @return DO对象
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "gmtCreate", ignore = true)
    @Mapping(target = "gmtModified", ignore = true)
    @Mapping(target = "deleted", ignore = true)
    public abstract AiDatasetDO param2do(AiDatasetParam param);

    /**
     * DO对象转换为模型对象
     *
     * @param datasetDO DO对象
     * @return 模型对象
     */
    @Mapping(target = "tableNames", ignore = true)
    @Mapping(target = "tableCount", ignore = true)
    @Mapping(target = "dataSourceName", ignore = true)
    public abstract AiDataset do2model(AiDatasetDO datasetDO);

    /**
     * 模型对象转换为参数
     *
     * @param dataset 模型对象
     * @return 参数
     */
    @Mapping(target = "tableNames", ignore = true)
    public abstract AiDatasetParam model2param(AiDataset dataset);
}
