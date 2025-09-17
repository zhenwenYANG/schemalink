package ai.chat2db.server.domain.api.service;

import ai.chat2db.server.domain.api.model.AiDataset;
import ai.chat2db.server.domain.api.param.AiDatasetParam;
import ai.chat2db.server.domain.api.param.AiDatasetQueryParam;
import ai.chat2db.server.tools.base.wrapper.result.ActionResult;
import ai.chat2db.server.tools.base.wrapper.result.DataResult;
import ai.chat2db.server.tools.base.wrapper.result.ListResult;
import ai.chat2db.server.tools.base.wrapper.result.PageResult;

import java.util.List;

/**
 * AI数据集服务接口
 *
 * @author chat2db
 * @since 2024-01-01
 */
public interface AiDatasetService {

    /**
     * 创建AI数据集
     * @param param 数据集参数
     * @return 创建结果
     */
    DataResult<Long> createAiDataset(AiDatasetParam param);

    /**
     * 更新AI数据集
     * @param param 数据集参数
     * @return 更新结果
     */
    ActionResult updateAiDataset(AiDatasetParam param);

    /**
     * 删除AI数据集
     * @param id 数据集ID
     * @return 删除结果
     */
    ActionResult deleteAiDataset(Long id);

    /**
     * 根据ID查询AI数据集
     * @param id 数据集ID
     * @return 数据集详情
     */
    DataResult<AiDataset> findById(Long id);

    /**
     * 分页查询AI数据集
     * @param param 查询参数
     * @return 分页结果
     */
    PageResult<AiDataset> queryPage(AiDatasetQueryParam param);

    /**
     * 查询用户的AI数据集列表
     * @param param 查询参数
     * @return 数据集列表
     */
    ListResult<AiDataset> queryList(AiDatasetQueryParam param);

    /**
     * 根据数据集ID获取表名列表
     * @param datasetId 数据集ID
     * @return 表名列表
     */
    ListResult<String> getTableNames(Long datasetId);
}
