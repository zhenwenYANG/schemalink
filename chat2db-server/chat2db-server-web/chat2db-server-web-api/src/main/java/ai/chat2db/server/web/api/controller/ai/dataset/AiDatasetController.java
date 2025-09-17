package ai.chat2db.server.web.api.controller.ai.dataset;

import ai.chat2db.server.domain.api.model.AiDataset;
import ai.chat2db.server.domain.api.param.AiDatasetParam;
import ai.chat2db.server.domain.api.param.AiDatasetQueryParam;
import ai.chat2db.server.domain.api.service.AiDatasetService;
import ai.chat2db.server.tools.base.wrapper.result.ActionResult;
import ai.chat2db.server.tools.base.wrapper.result.DataResult;
import ai.chat2db.server.tools.base.wrapper.result.ListResult;
import ai.chat2db.server.tools.base.wrapper.result.PageResult;
import ai.chat2db.server.web.api.aspect.ConnectionInfoAspect;
import ai.chat2db.server.web.api.controller.ai.dataset.converter.AiDatasetWebConverter;
import ai.chat2db.server.web.api.controller.ai.dataset.request.AiDatasetCreateRequest;
import ai.chat2db.server.web.api.controller.ai.dataset.request.AiDatasetQueryRequest;
import ai.chat2db.server.web.api.controller.ai.dataset.request.AiDatasetUpdateRequest;
import ai.chat2db.server.web.api.controller.ai.dataset.vo.AiDatasetVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import java.util.List;

/**
 * AI数据集管理控制器
 *
 * @author chat2db
 * @since 2024-01-01
 */
@Slf4j
@RestController
@ConnectionInfoAspect
@RequestMapping("/api/ai/dataset")
public class AiDatasetController {

    @Autowired
    private AiDatasetService aiDatasetService;

    @Autowired
    private AiDatasetWebConverter aiDatasetWebConverter;

    /**
     * 创建AI数据集
     *
     * @param request 创建请求
     * @return 创建结果
     */
    @PostMapping("/create")
    public DataResult<Long> createDataset(@Valid @RequestBody AiDatasetCreateRequest request) {
        AiDatasetParam param = aiDatasetWebConverter.createRequest2param(request);
        return aiDatasetService.createAiDataset(param);
    }

    /**
     * 更新AI数据集
     *
     * @param request 更新请求
     * @return 更新结果
     */
    @PostMapping("/update")
    public ActionResult updateDataset(@Valid @RequestBody AiDatasetUpdateRequest request) {
        AiDatasetParam param = aiDatasetWebConverter.updateRequest2param(request);
        return aiDatasetService.updateAiDataset(param);
    }

    /**
     * 删除AI数据集
     *
     * @param id 数据集ID
     * @return 删除结果
     */
    @DeleteMapping("/{id}")
    public ActionResult deleteDataset(@PathVariable Long id) {
        return aiDatasetService.deleteAiDataset(id);
    }

    /**
     * 根据ID查询AI数据集详情
     *
     * @param id 数据集ID
     * @return 数据集详情
     */
    @GetMapping("/{id}")
    public DataResult<AiDatasetVO> getDataset(@PathVariable Long id) {
        DataResult<AiDataset> result = aiDatasetService.findById(id);
        if (!result.success() || result.getData() == null) {
            return DataResult.empty();
        }
        AiDatasetVO vo = aiDatasetWebConverter.model2vo(result.getData());
        return DataResult.of(vo);
    }

    /**
     * 分页查询AI数据集
     *
     * @param request 查询请求
     * @return 分页结果
     */
    @PostMapping("/page")
    public PageResult<AiDatasetVO> queryPage(@RequestBody AiDatasetQueryRequest request) {
        AiDatasetQueryParam param = aiDatasetWebConverter.queryRequest2param(request);
        PageResult<AiDataset> result = aiDatasetService.queryPage(param);
        
        if (!result.success() || result.getData() == null) {
            return PageResult.empty(request.getPageNo(), request.getPageSize());
        }
        
        List<AiDatasetVO> voList = aiDatasetWebConverter.models2vos(result.getData());
        return PageResult.of(voList, result.getTotal(), result.getPageNo(), result.getPageSize());
    }

    /**
     * 查询AI数据集列表
     *
     * @param request 查询请求
     * @return 数据集列表
     */
    @PostMapping("/list")
    public ListResult<AiDatasetVO> queryList(@RequestBody AiDatasetQueryRequest request) {
        AiDatasetQueryParam param = aiDatasetWebConverter.queryRequest2param(request);
        ListResult<AiDataset> result = aiDatasetService.queryList(param);
        
        if (!result.success() || result.getData() == null) {
            return ListResult.empty();
        }
        
        List<AiDatasetVO> voList = aiDatasetWebConverter.models2vos(result.getData());
        return ListResult.of(voList);
    }

    /**
     * 获取数据集关联的表名列表
     *
     * @param datasetId 数据集ID
     * @return 表名列表
     */
    @GetMapping("/{datasetId}/tables")
    public ListResult<String> getDatasetTables(@PathVariable Long datasetId) {
        return aiDatasetService.getTableNames(datasetId);
    }
}
