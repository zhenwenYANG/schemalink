package ai.chat2db.server.web.api.controller.ai.dataset.converter;

import ai.chat2db.server.domain.api.model.AiDataset;
import ai.chat2db.server.domain.api.param.AiDatasetParam;
import ai.chat2db.server.domain.api.param.AiDatasetQueryParam;
import ai.chat2db.server.web.api.controller.ai.dataset.request.AiDatasetCreateRequest;
import ai.chat2db.server.web.api.controller.ai.dataset.request.AiDatasetQueryRequest;
import ai.chat2db.server.web.api.controller.ai.dataset.request.AiDatasetUpdateRequest;
import ai.chat2db.server.web.api.controller.ai.dataset.vo.AiDatasetVO;
import org.mapstruct.Mapper;

import java.util.List;

/**
 * AI数据集Web层转换器
 *
 * @author chat2db
 * @since 2024-01-01
 */
@Mapper(componentModel = "spring")
public abstract class AiDatasetWebConverter {

    /**
     * 创建请求转换为参数
     *
     * @param request 创建请求
     * @return 参数
     */
    public abstract AiDatasetParam createRequest2param(AiDatasetCreateRequest request);

    /**
     * 更新请求转换为参数
     *
     * @param request 更新请求
     * @return 参数
     */
    public abstract AiDatasetParam updateRequest2param(AiDatasetUpdateRequest request);

    /**
     * 查询请求转换为参数
     *
     * @param request 查询请求
     * @return 参数
     */
    public abstract AiDatasetQueryParam queryRequest2param(AiDatasetQueryRequest request);

    /**
     * 模型转换为VO
     *
     * @param dataset 模型
     * @return VO
     */
    public abstract AiDatasetVO model2vo(AiDataset dataset);

    /**
     * 模型列表转换为VO列表
     *
     * @param datasets 模型列表
     * @return VO列表
     */
    public abstract List<AiDatasetVO> models2vos(List<AiDataset> datasets);
}
