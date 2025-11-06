package ai.chat2db.server.web.api.controller.ai;

import ai.chat2db.server.domain.api.enums.AiSqlSourceEnum;
import ai.chat2db.server.domain.api.model.AiDataset;
import ai.chat2db.server.domain.api.model.Config;
import ai.chat2db.server.domain.api.model.DataSource;
import ai.chat2db.server.domain.api.param.ShowCreateTableParam;
import ai.chat2db.server.domain.api.param.TableQueryParam;
import ai.chat2db.server.domain.api.service.ConfigService;
import ai.chat2db.server.domain.api.service.DataSourceService;
import ai.chat2db.server.domain.api.service.CustomCommentService;
import ai.chat2db.server.domain.api.service.TableService;
import ai.chat2db.server.domain.api.service.AiDatasetService;
import ai.chat2db.server.tools.base.enums.WhiteListTypeEnum;
import ai.chat2db.server.tools.base.wrapper.result.DataResult;
import ai.chat2db.server.tools.common.exception.ParamBusinessException;
import ai.chat2db.server.tools.common.util.EasyEnumUtils;
import ai.chat2db.spi.model.Table;
import ai.chat2db.spi.model.TableColumn;
import ai.chat2db.server.domain.api.param.TableSelector;
import ai.chat2db.server.web.api.aspect.ConnectionInfoAspect;
import ai.chat2db.server.web.api.controller.ai.azure.client.AzureOpenAIClient;
import ai.chat2db.server.web.api.controller.ai.azure.listener.AzureOpenAIEventSourceListener;
import ai.chat2db.server.web.api.controller.ai.azure.model.AzureChatMessage;
import ai.chat2db.server.web.api.controller.ai.azure.model.AzureChatRole;
import ai.chat2db.server.web.api.controller.ai.baichuan.client.BaichuanAIClient;
import ai.chat2db.server.web.api.controller.ai.baichuan.listener.BaichuanChatAIEventSourceListener;
import ai.chat2db.server.web.api.controller.ai.chat2db.client.Chat2dbAIClient;
import ai.chat2db.server.web.api.controller.ai.chat2db.listener.Chat2dbAIEventSourceListener;
import ai.chat2db.server.web.api.controller.ai.claude.client.ClaudeAIClient;
import ai.chat2db.server.web.api.controller.ai.claude.listener.ClaudeAIEventSourceListener;
import ai.chat2db.server.web.api.controller.ai.claude.model.ClaudeChatCompletionsOptions;
import ai.chat2db.server.web.api.controller.ai.claude.model.ClaudeChatMessage;
import ai.chat2db.server.web.api.controller.ai.config.LocalCache;
import ai.chat2db.server.web.api.controller.ai.converter.ChatConverter;
import ai.chat2db.server.web.api.controller.ai.enums.PromptType;
import ai.chat2db.server.web.api.controller.ai.fastchat.client.FastChatAIClient;
import ai.chat2db.server.web.api.controller.ai.fastchat.embeddings.FastChatEmbeddingResponse;
import ai.chat2db.server.web.api.controller.ai.fastchat.listener.FastChatAIEventSourceListener;
import ai.chat2db.server.web.api.controller.ai.fastchat.model.FastChatMessage;
import ai.chat2db.server.web.api.controller.ai.fastchat.model.FastChatRole;
import ai.chat2db.server.web.api.controller.ai.openai.client.OpenAIClient;
import ai.chat2db.server.web.api.controller.ai.openai.listener.OpenAIEventSourceListener;
import ai.chat2db.server.web.api.controller.ai.request.ChatQueryRequest;
import ai.chat2db.server.web.api.controller.ai.request.ChatRequest;
import ai.chat2db.server.web.api.controller.ai.request.EnhancedChatQueryRequest;
import ai.chat2db.server.web.api.controller.ai.rest.client.RestAIClient;
import ai.chat2db.server.web.api.controller.ai.service.SmartDatasetMatcher;
import ai.chat2db.server.web.api.controller.ai.rest.listener.RestAIEventSourceListener;
import ai.chat2db.server.web.api.controller.ai.tongyi.client.TongyiChatAIClient;
import ai.chat2db.server.web.api.controller.ai.tongyi.listener.TongyiChatAIEventSourceListener;
import ai.chat2db.server.web.api.controller.ai.wenxin.client.WenxinAIClient;
import ai.chat2db.server.web.api.controller.ai.wenxin.listener.WenxinAIEventSourceListener;
import ai.chat2db.server.web.api.controller.ai.zhipu.client.ZhipuChatAIClient;
import ai.chat2db.server.web.api.controller.ai.zhipu.listener.ZhipuChatAIEventSourceListener;
import ai.chat2db.server.web.api.http.GatewayClientService;
import ai.chat2db.server.web.api.http.model.EsTableSchema;
import ai.chat2db.server.web.api.http.model.TableSchema;
import ai.chat2db.server.web.api.http.request.EsTableSchemaRequest;
import ai.chat2db.server.web.api.http.request.TableSchemaRequest;
import ai.chat2db.server.web.api.http.request.WhiteListRequest;
import ai.chat2db.server.web.api.http.response.EsTableSchemaResponse;
import ai.chat2db.server.web.api.http.response.TableSchemaResponse;
import ai.chat2db.server.web.api.util.ApplicationContextUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.alibaba.fastjson2.JSON;
import com.google.common.collect.Lists;
import com.unfbx.chatgpt.entity.chat.Message;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import ai.chat2db.server.web.api.aspect.ConnectionInfoHandler;
import ai.chat2db.spi.sql.Chat2DBContext;
import ai.chat2db.spi.sql.ConnectInfo;

/**
 * description：
 *
 * @author https:www.unfbx.com
 * @date 2023-03-01
 */
@RestController
@ConnectionInfoAspect
@RequestMapping("/api/ai")
@Slf4j
public class ChatController {

    @Autowired
    private TableService tableService;

    @Autowired
    private CustomCommentService customCommentService;

    @Autowired
    private ChatConverter chatConverter;

    @Autowired
    private DataSourceService dataSourceService;

    @Autowired
    private AiDatasetService aiDatasetService;

    @Autowired
    private SmartDatasetMatcher smartDatasetMatcher;

    @Autowired
    private ConnectionInfoHandler connectionInfoHandler;

    @Value("${chatgpt.context.length}")
    private Integer contextLength;

    @Value("${chatgpt.version}")
    private String gptVersion;

    @Resource
    private GatewayClientService gatewayClientService;

    /**
     * chat timeout
     */
    private static final Long CHAT_TIMEOUT = Duration.ofMinutes(50).toMillis();

    /**
     * Maximum number of tokens for prompts
     */
    private Integer MAX_PROMPT_LENGTH = 3850;

    /**
     * token conversion string length
     */
    private Integer TOKEN_CONVERT_CHAR_LENGTH = 4;

    /**
     * Return token size
     */
    private Integer RETURN_TOKEN_LENGTH = 150;


    /**
     * Custom model streaming output interface DEMO
     * <p>
     *     Note: For custom AI that uses its own local streaming output, the interface input and output must be consistent with this sample.
     * </p>
     *
     * @param queryRequest
     * @return
     * @throws IOException
     */
    @PostMapping("/custom/stream/chat")
    @CrossOrigin
    public SseEmitter customChat(@RequestBody ChatRequest queryRequest) throws IOException {
        SseEmitter emitter = new SseEmitter(CHAT_TIMEOUT);

        // Set event handler for SSEEmitter
        emitter.onCompletion(() -> log.info(LocalDateTime.now() + ", on completion"));
        emitter.onTimeout(() -> {
            log.info(LocalDateTime.now() + ", uid# on timeout");
            emitter.complete();
        });

        // Start a new thread to generate SSE events
        new Thread(() -> {
            try {
                for (int i = 0; i < 10; i++) {
                    emitter.send(SseEmitter.event().name("message").data("Event " + i));
                    Thread.sleep(1000);
                }
            } catch (Exception e) {
                emitter.completeWithError(e);
            } finally {
                emitter.complete();
            }
        }).start();

        return emitter;
    }

    /**
     * Custom model non-streaming output interface DEMO
     * <p>
     *       Note: Use your own local flying flow output to customize the AI. The interface input and output must be consistent with this sample.
     * </p>
     *
     * @param queryRequest
     * @return
     * @throws IOException
     */
    @PostMapping("/custom/non/stream/chat")
    @CrossOrigin
    public String customNonStreamChat(@RequestBody ChatRequest queryRequest) throws IOException {
        String data = "The custom AI sample interface is connected successfully! ! ! !";
        return data;
    }

    /**
     * SQL conversion model
     *
     * @param queryRequest
     * @param headers
     * @return
     * @throws IOException
     */
    @GetMapping("/chat")
    @CrossOrigin
    public SseEmitter completions(ChatQueryRequest queryRequest, 
                                  @RequestHeader Map<String, String> headers,
                                  @RequestParam(value = "tableNames", required = false) String tableNamesCsv)
        throws IOException {
        //The default timeout is 30 seconds. If set to 0L, it will never timeout.
        SseEmitter sseEmitter = new SseEmitter(CHAT_TIMEOUT);
        String uid = headers.get("uid");
        if (StrUtil.isBlank(uid)) {
            throw new ParamBusinessException("uid");
        }

        //Prompt message cannot be empty
        if (StringUtils.isBlank(queryRequest.getMessage())) {
            throw new ParamBusinessException("message");
        }

        // Parse tableNames from GET param ONLY when no datasetId provided
        if (queryRequest.getDatasetId() == null 
            && (queryRequest.getTableNames() == null || queryRequest.getTableNames().isEmpty()) 
            && StringUtils.isNotBlank(tableNamesCsv)) {
            List<String> tableNames = java.util.Arrays.stream(tableNamesCsv.split(","))
                .map(String::trim)
                .filter(StringUtils::isNotBlank)
                .collect(java.util.stream.Collectors.toList());
            queryRequest.setTableNames(tableNames);
            log.info("ChatController: No datasetId provided, using GET tableNames: {}", tableNames);
        }

        return distributeAISql(queryRequest, sseEmitter, uid);
    }

    /**
     * Enhanced SQL generation with smart dataset matching
     * 增强版SQL生成接口，可根据对话内容自动匹配最合适的数据集
     *
     * @param queryRequest enhanced chat query request
     * @param headers request headers
     * @return SseEmitter for streaming response
     * @throws IOException if streaming fails
     */
    @GetMapping("/enhanced-chat")
    @CrossOrigin
    public SseEmitter enhancedChat(EnhancedChatQueryRequest queryRequest, 
                                   @RequestHeader Map<String, String> headers)
        throws IOException {
        // 默认超时时间
        SseEmitter sseEmitter = new SseEmitter(CHAT_TIMEOUT);

        // 消息内容不能为空
        if (StringUtils.isBlank(queryRequest.getMessage())) {
            throw new ParamBusinessException("message");
        }

        log.info("EnhancedChat: Processing request, message: {}", queryRequest.getMessage());
        log.info("EnhancedChat: Request parameters - datasetId: {}, dataSourceId: {}, enableSmartMatching: {}, threshold: {}",
            queryRequest.getDatasetId(), queryRequest.getDataSourceId(), queryRequest.getEnableSmartMatching(), queryRequest.getMatchingThreshold());

        // 数据集选择：优先使用手动指定，否则自动智能匹配（保底策略）
        AiDataset matchedDataset = null;
        
        // 【模式1】手动指定数据集（优先级最高）
        if (queryRequest.getDatasetId() != null) {
            log.info("EnhancedChat: [Mode 1] Using manually specified datasetId: {}", queryRequest.getDatasetId());
            try {
                var datasetResult = aiDatasetService.findById(queryRequest.getDatasetId());
                if (datasetResult.success() && datasetResult.getData() != null) {
                    matchedDataset = datasetResult.getData();
                    log.info("EnhancedChat: ✅ Manually specified dataset found: {} (dataSource: {}, database: {})", 
                        matchedDataset.getName(), matchedDataset.getDataSourceId(), matchedDataset.getDatabaseName());
                } else {
                    throw new ParamBusinessException("Dataset with id " + queryRequest.getDatasetId() + " not found");
                }
            } catch (Exception e) {
                log.error("EnhancedChat: ❌ Error loading specified dataset: {}", e.getMessage(), e);
                if (e instanceof ParamBusinessException) {
                    throw e;
                }
                throw new ParamBusinessException("Failed to load dataset: " + e.getMessage());
            }
        }
        // 【模式2】智能数据集匹配（自动兜底，不管 enableSmartMatching 参数）
        else {
            try {
                log.info("EnhancedChat: [Mode 2] No datasetId specified, starting AUTOMATIC smart dataset matching...");
                matchedDataset = smartDatasetMatcher.findBestMatchingDataset(queryRequest, null);
                
                if (matchedDataset != null) {
                    log.info("EnhancedChat: ✅ Smart matching found dataset: {} (id: {}, dataSource: {}, database: {})", 
                        matchedDataset.getName(), matchedDataset.getId(), 
                        matchedDataset.getDataSourceId(), matchedDataset.getDatabaseName());
                } else {
                    // 只有在系统中完全没有数据集时，或所有数据集的dataSource都无效时才会到这里
                    log.error("EnhancedChat: ❌ No valid datasets found! Either no datasets exist or all datasets have invalid dataSourceId.");
                    throw new ParamBusinessException("No valid datasets found. Please check: 1) At least one dataset exists, 2) Dataset's dataSourceId points to a valid data source.");
                }
            } catch (Exception e) {
                log.error("EnhancedChat: ❌ Error during smart dataset matching: {}", e.getMessage(), e);
                if (e instanceof ParamBusinessException) {
                    throw e;
                }
                throw new ParamBusinessException("Smart dataset matching failed: " + e.getMessage());
            }
        }

        // 验证数据集数据完整性
        if (matchedDataset.getDataSourceId() == null) {
            log.error("EnhancedChat: Dataset {} has null dataSourceId", matchedDataset.getId());
            throw new ParamBusinessException("Dataset " + matchedDataset.getName() + " is missing dataSourceId. Please update the dataset configuration.");
        }
        
        // 转换为标准ChatQueryRequest
        ChatQueryRequest standardRequest = convertToStandardRequest(queryRequest, matchedDataset);
        log.info("EnhancedChat: Converted to standard request with datasetId: {}, dataSourceId: {}", 
            matchedDataset.getId(), matchedDataset.getDataSourceId());

        // 兜底：显式写入数据集的表名，避免后续查询失败导致表为空
        try {
            var tableNamesRes = aiDatasetService.getTableNames(matchedDataset.getId());
            if (tableNamesRes != null && tableNamesRes.success() && tableNamesRes.getData() != null
                && !tableNamesRes.getData().isEmpty()) {
                standardRequest.setTableNames(tableNamesRes.getData());
                log.info("EnhancedChat: Explicitly set dataset tables: {}", tableNamesRes.getData());
            }
        } catch (Exception e) {
            log.warn("EnhancedChat: Failed to load table names for dataset {}: {}", matchedDataset.getId(), e.getMessage());
        }

        // 手动在上下文中放入 ConnectInfo，保证后续表结构查询可用
        try {
            log.info("EnhancedChat: Creating ConnectInfo with dataSourceId: {}, database: {}", 
                standardRequest.getDataSourceId(), standardRequest.getDatabaseName());
            
            ConnectInfo connectInfo = connectionInfoHandler.toInfo(
                    standardRequest.getDataSourceId(),
                    standardRequest.getDatabaseName(),
                    null,
                    standardRequest.getSchemaName());
            Chat2DBContext.putContext(connectInfo);

            // 【新增】在流式响应开始前，先发送匹配到的数据集和数据源信息
            sendDatasetMetadata(sseEmitter, matchedDataset);

            // 使用现有的分发逻辑处理请求（不依赖外部uid）
            return distributeAISql(standardRequest, sseEmitter);
        } finally {
            // 清理线程上下文，避免连接泄漏
            Chat2DBContext.removeContext();
        }
    }

    /**
     * 发送数据集元数据到SSE流
     * 在SQL生成流式响应开始前，先发送匹配到的数据集和数据源信息
     */
    private void sendDatasetMetadata(SseEmitter sseEmitter, AiDataset dataset) {
        try {
            // 构造元数据JSON
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("type", "dataset_metadata");
            metadata.put("datasetId", dataset.getId());
            metadata.put("datasetName", dataset.getName());
            metadata.put("dataSourceId", dataset.getDataSourceId());
            metadata.put("databaseName", dataset.getDatabaseName());
            metadata.put("schemaName", dataset.getSchemaName());
            
            // 转换为JSON字符串
            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            String metadataJson = mapper.writeValueAsString(metadata);
            
            // 发送元数据事件
            sseEmitter.send(SseEmitter.event()
                .name("dataset_metadata")
                .data(metadataJson));
            
            log.info("EnhancedChat: Sent dataset metadata - datasetId: {}, dataSourceId: {}", 
                dataset.getId(), dataset.getDataSourceId());
        } catch (Exception e) {
            log.warn("EnhancedChat: Failed to send dataset metadata: {}", e.getMessage());
            // 元数据发送失败不影响主流程，只记录警告
        }
    }

    /**
     * 从请求头中获取用户ID
     */
    private Long getUserId(Map<String, String> headers) {
        // 尝试从不同的header字段获取用户ID
        String userIdStr = headers.get("user-id");
        if (StringUtils.isBlank(userIdStr)) {
            userIdStr = headers.get("userId");
        }
        
        if (StringUtils.isNotBlank(userIdStr)) {
            try {
                return Long.parseLong(userIdStr);
            } catch (NumberFormatException e) {
                log.warn("EnhancedChat: Invalid userId format: {}", userIdStr);
            }
        }
        
        return null;
    }

    /**
     * 将增强版请求转换为标准请求
     * 使用数据集中包含的完整连接信息
     */
    private ChatQueryRequest convertToStandardRequest(EnhancedChatQueryRequest enhancedRequest, AiDataset dataset) {
        ChatQueryRequest standardRequest = new ChatQueryRequest();
        
        // 从数据集中获取连接信息
        standardRequest.setDataSourceId(dataset.getDataSourceId());
        standardRequest.setDatabaseName(dataset.getDatabaseName());
        standardRequest.setSchemaName(dataset.getSchemaName());
        
        // 复制请求中的其他属性
        standardRequest.setMessage(enhancedRequest.getMessage());
        standardRequest.setPromptType(enhancedRequest.getPromptType());
        standardRequest.setDestSqlType(enhancedRequest.getDestSqlType());
        standardRequest.setExt(enhancedRequest.getExt());
        
        // 设置匹配到的数据集ID
        standardRequest.setDatasetId(dataset.getId());
        
        return standardRequest;
    }

    /**
     * distribute with different AI
     *
     * @return
     */
    public SseEmitter distributeAISql(ChatQueryRequest queryRequest, SseEmitter sseEmitter, String uid) throws IOException {
        ConfigService configService = ApplicationContextUtil.getBean(ConfigService.class);
        Config config = configService.find(RestAIClient.AI_SQL_SOURCE).getData();
        String aiSqlSource = AiSqlSourceEnum.CHAT2DBAI.getCode();
        if (Objects.nonNull(config)) {
            aiSqlSource = config.getContent();
        }
        AiSqlSourceEnum aiSqlSourceEnum = AiSqlSourceEnum.getByName(aiSqlSource);
        if (Objects.isNull(aiSqlSourceEnum)) {
            aiSqlSourceEnum = AiSqlSourceEnum.OPENAI;
        }
        uid = aiSqlSourceEnum.getCode() + uid;
        switch (Objects.requireNonNull(aiSqlSourceEnum)) {
            case OPENAI :
                return chatWithOpenAi(queryRequest, sseEmitter, uid);
            case CHAT2DBAI:
                return chatWithChat2dbAi(queryRequest, sseEmitter, uid);
            case RESTAI :
                return chatWithRestAi(queryRequest, sseEmitter, uid);
            case FASTCHATAI:
                return chatWithFastChatAi(queryRequest, sseEmitter, uid);
            case AZUREAI :
                return chatWithAzureAi(queryRequest, sseEmitter, uid);
            case CLAUDEAI:
                return chatWithClaudeAi(queryRequest, sseEmitter, uid);
            case WENXINAI:
                return chatWithWenxinAi(queryRequest, sseEmitter, uid);
            case BAICHUANAI:
                return chatWithBaichuanAi(queryRequest, sseEmitter, uid);
            case TONGYIQIANWENAI:
                return chatWithTongyiChatAi(queryRequest, sseEmitter, uid);
            case ZHIPUAI:
                return chatWithZhipuChatAi(queryRequest, sseEmitter, uid);
        }
        return chatWithOpenAi(queryRequest, sseEmitter, uid);
    }

    /**
     * distribute with different AI (no external uid)
     *
     * @return
     */
    public SseEmitter distributeAISql(ChatQueryRequest queryRequest, SseEmitter sseEmitter) throws IOException {
        String uid = "enhanced-" + java.util.UUID.randomUUID();
        return distributeAISql(queryRequest, sseEmitter, uid);
    }

    /**
     * Chat using a custom AI interface
     *
     * @param prompt
     * @param sseEmitter
     * @return
     */
    private SseEmitter chatWithRestAi(ChatQueryRequest queryRequest, SseEmitter sseEmitter, String uid) throws IOException {
        String prompt = buildPrompt(queryRequest);
        List<FastChatMessage> messages = getFastChatMessage(uid, prompt);

        buildSseEmitter(sseEmitter, uid);

        RestAIEventSourceListener restAIEventSourceListener = new RestAIEventSourceListener(sseEmitter);
        RestAIClient.getInstance().streamCompletions(messages, restAIEventSourceListener);
        LocalCache.CACHE.put(uid, JSONUtil.toJsonStr(messages), LocalCache.TIMEOUT);
        return sseEmitter;
    }

    /**
     * Using the OPENAI SQL interface
     *
     * @param queryRequest
     * @param sseEmitter
     * @param uid
     * @return
     * @throws IOException
     */
    private SseEmitter chatWithOpenAi(ChatQueryRequest queryRequest, SseEmitter sseEmitter, String uid)
        throws IOException {
        String prompt = buildPrompt(queryRequest);
        if (prompt.length() / TOKEN_CONVERT_CHAR_LENGTH > MAX_PROMPT_LENGTH) {
            log.error("The prompt exceeds the maximum length: {}, input length: {}, please re-enter", MAX_PROMPT_LENGTH,
                prompt.length() / TOKEN_CONVERT_CHAR_LENGTH);
            throw new ParamBusinessException();
        }

        List<Message> messages = new ArrayList<>();
        prompt = prompt.replaceAll("#", "");
        log.info(prompt);
        Message currentMessage = Message.builder().content(prompt).role(Message.Role.USER).build();
        messages.add(currentMessage);
        buildSseEmitter(sseEmitter, uid);

        OpenAIEventSourceListener openAIEventSourceListener = new OpenAIEventSourceListener(sseEmitter);
        OpenAIClient.getInstance().streamChatCompletion(messages, openAIEventSourceListener);
        LocalCache.CACHE.put(uid, JSONUtil.toJsonStr(messages), LocalCache.TIMEOUT);
        return sseEmitter;
    }

    /**
     * Using the OPENAI SQL interface
     *
     * @param queryRequest
     * @param sseEmitter
     * @param uid
     * @return
     * @throws IOException
     */
    private SseEmitter chatWithChat2dbAi(ChatQueryRequest queryRequest, SseEmitter sseEmitter, String uid)
        throws IOException {
        String prompt = buildPrompt(queryRequest);
        if (prompt.length() / TOKEN_CONVERT_CHAR_LENGTH > MAX_PROMPT_LENGTH) {
            log.error("exceed max token length:{}，input length:{}", MAX_PROMPT_LENGTH,
                prompt.length() / TOKEN_CONVERT_CHAR_LENGTH);
            throw new ParamBusinessException();
        }

        prompt = prompt.replaceAll("#", "");
        log.info(prompt);
        Message currentMessage = Message.builder().content(prompt).role(Message.Role.USER).build();
        List<Message> messages = new ArrayList<>();
        messages.add(currentMessage);
        buildSseEmitter(sseEmitter, uid);

        Chat2dbAIEventSourceListener openAIEventSourceListener = new Chat2dbAIEventSourceListener(sseEmitter);
        Chat2dbAIClient.getInstance().streamCompletions(messages, openAIEventSourceListener);
        LocalCache.CACHE.put(uid, JSONUtil.toJsonStr(messages), LocalCache.TIMEOUT);
        return sseEmitter;
    }

    /**
     * chat with azure openai
     *
     * @param queryRequest
     * @param sseEmitter
     * @param uid
     * @return
     * @throws IOException
     */
    private SseEmitter chatWithAzureAi(ChatQueryRequest queryRequest, SseEmitter sseEmitter, String uid) throws IOException {
        String prompt = buildPrompt(queryRequest);
        if (prompt.length() / TOKEN_CONVERT_CHAR_LENGTH > MAX_PROMPT_LENGTH) {
            log.error("The prompt exceeds the maximum length: {}, input length: {}, please re-enter", MAX_PROMPT_LENGTH,
                    prompt.length() / TOKEN_CONVERT_CHAR_LENGTH);
            throw new ParamBusinessException();
        }
        List<AzureChatMessage> messages = (List<AzureChatMessage>)LocalCache.CACHE.get(uid);
        if (CollectionUtils.isNotEmpty(messages)) {
            if (messages.size() >= contextLength) {
                messages = messages.subList(1, contextLength);
            }
        } else {
            messages = Lists.newArrayList();
        }
        AzureChatMessage currentMessage = new AzureChatMessage(AzureChatRole.USER).setContent(prompt);
        messages.add(currentMessage);

        buildSseEmitter(sseEmitter, uid);

        AzureOpenAIEventSourceListener sourceListener = new AzureOpenAIEventSourceListener(sseEmitter);
        AzureOpenAIClient.getInstance().streamCompletions(messages, sourceListener);
        LocalCache.CACHE.put(uid, messages, LocalCache.TIMEOUT);
        return sseEmitter;
    }

    /**
     * chat with fast chat openai
     *
     * @param queryRequest
     * @param sseEmitter
     * @param uid
     * @return
     * @throws IOException
     */
    private SseEmitter chatWithFastChatAi(ChatQueryRequest queryRequest, SseEmitter sseEmitter, String uid) throws IOException {
        String prompt = buildPrompt(queryRequest);
        List<FastChatMessage> messages = getFastChatMessage(uid, prompt);

        buildSseEmitter(sseEmitter, uid);

        FastChatAIEventSourceListener sourceListener = new FastChatAIEventSourceListener(sseEmitter);
        FastChatAIClient.getInstance().streamCompletions(messages, sourceListener);
        LocalCache.CACHE.put(uid, messages, LocalCache.TIMEOUT);
        return sseEmitter;
    }

    /**
     * chat with zhipu chat openai
     *
     * @param queryRequest
     * @param sseEmitter
     * @param uid
     * @return
     * @throws IOException
     */
    private SseEmitter chatWithZhipuChatAi(ChatQueryRequest queryRequest, SseEmitter sseEmitter, String uid) throws IOException {
        String prompt = buildPrompt(queryRequest);
        List<FastChatMessage> messages = getFastChatMessage(uid, prompt);

        buildSseEmitter(sseEmitter, uid);

        ZhipuChatAIEventSourceListener sourceListener = new ZhipuChatAIEventSourceListener(sseEmitter);
        ZhipuChatAIClient.getInstance().streamCompletions(messages, sourceListener);
        LocalCache.CACHE.put(uid, messages, LocalCache.TIMEOUT);
        return sseEmitter;
    }

    /**
     * chat with tongyi chat openai
     *
     * @param queryRequest
     * @param sseEmitter
     * @param uid
     * @return
     * @throws IOException
     */
    private SseEmitter chatWithTongyiChatAi(ChatQueryRequest queryRequest, SseEmitter sseEmitter, String uid) throws IOException {
        String prompt = buildPrompt(queryRequest);
        List<FastChatMessage> messages = getFastChatMessage(uid, prompt);

        buildSseEmitter(sseEmitter, uid);

        TongyiChatAIEventSourceListener sourceListener = new TongyiChatAIEventSourceListener(sseEmitter);
        TongyiChatAIClient.getInstance().streamCompletions(messages, sourceListener);
        LocalCache.CACHE.put(uid, messages, LocalCache.TIMEOUT);
        return sseEmitter;
    }

    /**
     * chat with baichuan chat openai
     *
     * @param queryRequest
     * @param sseEmitter
     * @param uid
     * @return
     * @throws IOException
     */
    private SseEmitter chatWithBaichuanAi(ChatQueryRequest queryRequest, SseEmitter sseEmitter, String uid) throws IOException {
        String prompt = buildPrompt(queryRequest);
        List<FastChatMessage> messages = getFastChatMessage(uid, prompt);

        buildSseEmitter(sseEmitter, uid);

        BaichuanChatAIEventSourceListener sourceListener = new BaichuanChatAIEventSourceListener(sseEmitter);
        BaichuanAIClient.getInstance().streamCompletions(messages, sourceListener);
        LocalCache.CACHE.put(uid, messages, LocalCache.TIMEOUT);
        return sseEmitter;
    }

    /**
     * get fast chat message
     *
     * @param uid
     * @param prompt
     * @return
     */
    private List<FastChatMessage> getFastChatMessage(String uid, String prompt) {
        List<FastChatMessage> messages = (List<FastChatMessage>)LocalCache.CACHE.get(uid);
        if (CollectionUtils.isNotEmpty(messages)) {
            if (messages.size() >= contextLength) {
                messages = messages.subList(1, contextLength);
            }
        } else {
            messages = Lists.newArrayList();
        }
        FastChatMessage currentMessage = new FastChatMessage(FastChatRole.USER).setContent(prompt);
        messages.add(currentMessage);
        return messages;
    }

    /**
     * chat with wenxin chat openai
     *
     * @param queryRequest
     * @param sseEmitter
     * @param uid
     * @return
     * @throws IOException
     */
    private SseEmitter chatWithWenxinAi(ChatQueryRequest queryRequest, SseEmitter sseEmitter, String uid) throws IOException {
        String prompt = buildPrompt(queryRequest);
        List<FastChatMessage> messages = getFastChatMessage(uid, prompt);
        if (messages.size() >= 2 && messages.size() % 2 == 0) {
            messages.remove(messages.size() - 1);
        }

        buildSseEmitter(sseEmitter, uid);

        WenxinAIEventSourceListener sourceListener = new WenxinAIEventSourceListener(sseEmitter);
        WenxinAIClient.getInstance().streamCompletions(messages, sourceListener);
        LocalCache.CACHE.put(uid, messages, LocalCache.TIMEOUT);
        return sseEmitter;
    }


    /**
     * chat with claude ai
     *
     * @param queryRequest
     * @param sseEmitter
     * @param uid
     * @return
     * @throws IOException
     */
    private SseEmitter chatWithClaudeAi(ChatQueryRequest queryRequest, SseEmitter sseEmitter, String uid) throws IOException {
        String prompt = buildPrompt(queryRequest);
        ClaudeChatMessage claudeChatMessage = new ClaudeChatMessage();
        claudeChatMessage.setText(prompt);
        ClaudeChatCompletionsOptions chatCompletionsOptions = new ClaudeChatCompletionsOptions();
        chatCompletionsOptions.setPrompt(prompt);
        claudeChatMessage.setCompletion(chatCompletionsOptions);

        buildSseEmitter(sseEmitter, uid);

        ClaudeAIEventSourceListener sourceListener = new ClaudeAIEventSourceListener(sseEmitter);
        ClaudeAIClient.getInstance().streamCompletions(claudeChatMessage, sourceListener);
        return sseEmitter;
    }

    /**
     * construct sseEmitter
     *
     * @param sseEmitter
     * @param uid
     * @return
     * @throws IOException
     */
    private SseEmitter buildSseEmitter(SseEmitter sseEmitter, String uid) throws IOException {
        sseEmitter.send(SseEmitter.event().id(uid).name("connect successfully！！！！").data(LocalDateTime.now()).reconnectTime(3000));
        sseEmitter.onCompletion(() -> {
            log.info(LocalDateTime.now() + ", uid#" + uid + ", on completion");
        });
        sseEmitter.onTimeout(
            () -> log.info(LocalDateTime.now() + ", uid#" + uid + ", on timeout#" + sseEmitter.getTimeout()));
        sseEmitter.onError(
            throwable -> {
                try {
                    log.info(LocalDateTime.now() + ", uid#" + "765431" + ", on error#" + throwable.toString());
                    sseEmitter.send(SseEmitter.event().id("765431").name("An exception occurs!").data(throwable.getMessage())
                        .reconnectTime(3000));
                } catch (IOException e) {
                    log.error("An exception occurs!{}", e.getMessage(), e);
                }
            }
        );
        return sseEmitter;
    }

    /**
     * Build schema parameters
     * 支持跨库数据集：tableNames可能包含"database.table"格式的表名
     *
     * @param tableQueryParam
     * @param tableNames
     * @return
     */
    private String buildTableColumn(TableQueryParam tableQueryParam,
        List<String> tableNames) {
        if (CollectionUtils.isEmpty(tableNames)) {
            return "";
        }
        List<String> schemaContent = Lists.newArrayList();
        try {
             schemaContent = tableNames.stream().map(tableName -> {
                // 处理跨库表名：database.table 或纯表名
                TableQueryParam param = new TableQueryParam();
                param.setDataSourceId(tableQueryParam.getDataSourceId());
                
                if (tableName.contains(".")) {
                    // 包含库名的表名，如：xiaochi.user_table
                    int dotIndex = tableName.indexOf('.');
                    String databaseName = tableName.substring(0, dotIndex);
                    String realTableName = tableName.substring(dotIndex + 1);
                    
                    param.setDatabaseName(databaseName);
                    param.setSchemaName(tableQueryParam.getSchemaName()); // Schema保持不变
                    param.setTableName(realTableName);
                    
                    log.info("ChatController: Processing cross-database table: {} -> database: {}, table: {}", 
                            tableName, databaseName, realTableName);
                } else {
                    // 纯表名，使用原有的库名
                    param.setDatabaseName(tableQueryParam.getDatabaseName());
                    param.setSchemaName(tableQueryParam.getSchemaName());
                    param.setTableName(tableName);
                    
                    log.info("ChatController: Processing same-database table: {} in database: {}", 
                            tableName, tableQueryParam.getDatabaseName());
                }
                
                return buildTableDocWithPreferCustomComment(param);
            }).collect(Collectors.toList());
        } catch (Exception exception) {
            log.error("ChatController: Error querying table schema, continuing with empty schema", exception);
        }

        return JSON.toJSONString(schemaContent);
    }

    /**
     * Build a concise table schema doc with comments, preferring custom comments first.
     * Fallback to DB-native comments when custom comment is absent.
     */
    private String buildTableDocWithPreferCustomComment(TableQueryParam request) {
        try {
            log.info("ChatController: buildTableDoc for table: {}.{}", request.getDatabaseName(), request.getTableName());
            TableQueryParam param = new TableQueryParam();
            param.setDataSourceId(request.getDataSourceId());
            param.setDatabaseName(request.getDatabaseName());
            param.setSchemaName(request.getSchemaName());
            param.setTableName(request.getTableName());
            log.info("ChatController: querying table with param - dataSourceId: {}, databaseName: {}, schemaName: {}, tableName: {}", 
                param.getDataSourceId(), param.getDatabaseName(), param.getSchemaName(), param.getTableName());

            TableSelector selector = new TableSelector();
            selector.setColumnList(true);
            selector.setIndexList(false);
            DataResult<Table> tableRes = tableService.query(param, selector);
            log.info("ChatController: tableService.query result success: {}", tableRes != null && tableRes.success());
            Table t = tableRes.getData();
            if (t == null) {
                log.warn("ChatController: Table is null, falling back to DDL for table: {}", request.getTableName());
                return queryTableDdl(request.getTableName(), request);
            }
            log.info("ChatController: Table found: {}, columnCount: {}", t.getName(), 
                t.getColumnList() != null ? t.getColumnList().size() : 0);

            String customTableCmt = customCommentService.getTableComment(
                request.getDataSourceId(), request.getDatabaseName(), request.getSchemaName(), request.getTableName()
            ).getData();
            String tableComment = org.apache.commons.lang3.StringUtils.isNotBlank(customTableCmt) ? customTableCmt : t.getComment();

            StringBuilder sb = new StringBuilder();
            
            // 对于跨库表，显示完整的库名.表名格式
            String displayTableName = t.getName();
            if (org.apache.commons.lang3.StringUtils.isNotBlank(request.getDatabaseName())) {
                displayTableName = request.getDatabaseName() + "." + t.getName();
            }
            
            sb.append("TABLE ").append(displayTableName);
            if (org.apache.commons.lang3.StringUtils.isNotBlank(tableComment)) {
                sb.append(" COMMENT: ").append(tableComment);
            }
            sb.append("\nCOLUMNS:\n");
            if (t.getColumnList() != null) {
                for (TableColumn c : t.getColumnList()) {
                    String customColCmt = customCommentService.getColumnComment(
                        request.getDataSourceId(), request.getDatabaseName(), request.getSchemaName(), request.getTableName(), c.getName()
                    ).getData();
                    String colComment = org.apache.commons.lang3.StringUtils.isNotBlank(customColCmt) ? customColCmt : c.getComment();
                    sb.append("- ").append(c.getName());
                    if (org.apache.commons.lang3.StringUtils.isNotBlank(c.getColumnType())) {
                        sb.append(" ").append(c.getColumnType());
                    }
                    if (org.apache.commons.lang3.StringUtils.isNotBlank(colComment)) {
                        sb.append(" COMMENT: ").append(colComment);
                    }
                    sb.append("\n");
                }
            } else {
                log.warn("ChatController: No columns found for table: {}", displayTableName);
            }
            String result = sb.toString();
            log.info("ChatController: Built table doc length: {}, preview: {}", result.length(), 
                result.length() > 200 ? result.substring(0, 200) + "..." : result);
            return result;
        } catch (Exception e) {
            log.error("ChatController: Error building table doc for {}, falling back to DDL: {}", 
                request.getTableName(), e.getMessage(), e);
            // fallback to DDL on any error
            return queryTableDdl(request.getTableName(), request);
        }
    }

    /**
     * query table schema
     *
     * @param tableName
     * @param request
     * @return
     */
    private String queryTableDdl(String tableName, TableQueryParam request) {
        ShowCreateTableParam param = new ShowCreateTableParam();
        param.setTableName(tableName);
        param.setDataSourceId(request.getDataSourceId());
        param.setDatabaseName(request.getDatabaseName());
        param.setSchemaName(request.getSchemaName());
        DataResult<String> tableSchema = tableService.showCreateTable(param);
        return tableSchema.getData();
    }

    /**
     * build prompt
     *
     * @param queryRequest
     * @return
     */
    private String buildPrompt(ChatQueryRequest queryRequest) {
        if (PromptType.TEXT_GENERATION.getCode().equals(queryRequest.getPromptType())) {
            return queryRequest.getMessage();
        }

        // Query schema information
        String dataSourceType = queryDatabaseType(queryRequest);
        String properties = "";
        boolean hasCrossDatabaseTables = false;
        List<String> finalTableNames = null;
        
        log.info("ChatController: Input - datasetId: {}, tableNames: {}", queryRequest.getDatasetId(), queryRequest.getTableNames());
        
        // 优先使用数据集，但如果数据集查询失败，使用手动传入的表名作为后备
        if (queryRequest.getDatasetId() != null) {
            // 使用数据集模式：根据数据集ID查询绑定的表名
            log.info("ChatController: Using dataset mode with datasetId: {}", queryRequest.getDatasetId());
            try {
                var datasetResult = aiDatasetService.findById(queryRequest.getDatasetId());
                if (datasetResult.success() && datasetResult.getData() != null) {
                    finalTableNames = datasetResult.getData().getTableNames();
                    log.info("ChatController: Found {} tables from dataset: {}", 
                        finalTableNames != null ? finalTableNames.size() : 0, finalTableNames);
                } else {
                    log.warn("ChatController: Dataset not found for ID: {}, falling back to manual table selection", 
                        queryRequest.getDatasetId());
                    finalTableNames = queryRequest.getTableNames();
                }
            } catch (Exception e) {
                log.error("ChatController: Error querying dataset {}, falling back to manual table selection: {}", 
                    queryRequest.getDatasetId(), e.getMessage());
                finalTableNames = queryRequest.getTableNames();
            }
            // 强制后备：如果数据集模式失败且没有手动表名，直接失败
            if (CollectionUtils.isEmpty(finalTableNames)) {
                log.error("ChatController: Both dataset and manual tableNames are empty, cannot build schema");
                finalTableNames = Lists.newArrayList(); // 确保不是null
            }
        } else {
            // 使用手动选择的表名
            finalTableNames = queryRequest.getTableNames();
            log.info("ChatController: Using manual table selection mode");
        }
        
        if (CollectionUtils.isNotEmpty(finalTableNames)) {
            // 有指定表名（数据集模式或手动选表模式）
            TableQueryParam queryParam = chatConverter.chat2tableQuery(queryRequest);
            log.info("ChatController: Building table columns for final tables: {}", finalTableNames);
            
            // 检测是否有跨库表（表名包含"."的情况）
            hasCrossDatabaseTables = finalTableNames.stream()
                .anyMatch(tableName -> tableName.contains("."));
            log.info("ChatController: Has cross-database tables: {}", hasCrossDatabaseTables);
            
            properties = buildTableColumn(queryParam, finalTableNames);
        } else {
            // 没有指定表名，使用数据库Schema映射
            log.info("ChatController: No specific tables, using database schema mapping");
            properties = mappingDatabaseSchema(queryRequest);
        }
        
        String prompt = queryRequest.getMessage();
        String promptType = StringUtils.isBlank(queryRequest.getPromptType()) ? PromptType.NL_2_SQL.getCode()
            : queryRequest.getPromptType();
        PromptType pType = EasyEnumUtils.getEnum(PromptType.class, promptType);
        String ext = StringUtils.isNotBlank(queryRequest.getExt()) ? queryRequest.getExt() : "";
        
        // 构建schema属性提示，对跨库表添加特殊说明
        String crossDbInstruction = hasCrossDatabaseTables ? 
            "\n#\n### IMPORTANT: The tables come from different databases. You MUST use the full table names with backticks like `database`.`table` in your SQL queries to ensure they can be executed successfully.\n#" : "";

        // 强约束，避免模型编造表/列名，并指导中文含义映射到列注释
        String strictRules = "\n#\n### HARD CONSTRAINTS:\n"
            + "1) Only use the tables listed below. Do NOT invent or switch to any other table.\n"
            + "2) Only use columns that appear in the listed COLUMNS. Do NOT invent columns.\n"
            + "3) If the user mentions a Chinese term (e.g., 出料温度), select the column whose COMMENT contains the same meaning.\n"
            + "4) **CRITICAL**: Always wrap database names and table names with backticks (`) in your SQL.\n"
            + "   - For same-database tables: use `table_name`\n"
            + "   - For cross-database tables: use `database`.`table_name`\n"
            + "   - For columns: use `column_name` or `table`.`column_name`\n"
            + "   Example: SELECT `user_id`, `name` FROM `database1`.`user_table` WHERE `status` = 'active'\n"
            + "5) For '近一个月', use the last 30 days from now; for ClickHouse prefer: now() - INTERVAL 1 MONTH, toDate() for daily grouping.\n"
            + "6) Never use INFORMATION_SCHEMA.* in ClickHouse; count rows with SELECT count() FROM <table>.\n";
            
        String schemaProperty = StringUtils.isNotEmpty(properties) ? String.format(
            "### Please follow the below table properties and SQL input%s. %s%s%s\n#\n### %s SQL tables, with their properties:\n#\n# "
                + "%s\n#\n#\n### SQL input: %s", pType.getDescription(), ext, crossDbInstruction, strictRules, dataSourceType,
            properties, prompt) : String.format("### Please follow the below SQL input%s. %s\n#\n### SQL input: %s",
            pType.getDescription(), ext, prompt);
        switch (pType) {
            case SQL_2_SQL:
                schemaProperty = StringUtils.isNotBlank(queryRequest.getDestSqlType()) ? String.format(
                    "%s\n#\n### Target SQL type: %s", schemaProperty, queryRequest.getDestSqlType()) : String.format(
                    "%s\n#\n### Target SQL type: %s", schemaProperty, dataSourceType);
            default:
                break;
        }
        String cleanedInput = schemaProperty.replaceAll("[\r\t]", "");
        return cleanedInput;
    }

    /**
     * query chat2db apikey
     *
     * @return
     */
    public String getApiKey() {
        ConfigService configService = ApplicationContextUtil.getBean(ConfigService.class);
        Config config = configService.find(RestAIClient.AI_SQL_SOURCE).getData();
        String aiSqlSource = AiSqlSourceEnum.CHAT2DBAI.getCode();
        // only sync for chat2db ai
        if (Objects.isNull(config) || !aiSqlSource.equals(config.getContent())) {
            return null;
        }
        Config keyConfig = configService.find(Chat2dbAIClient.CHAT2DB_OPENAI_KEY).getData();
        if (Objects.isNull(keyConfig) || StringUtils.isBlank(keyConfig.getContent())) {
            return null;
        }
        return keyConfig.getContent();
    }

    /**
     * query database type
     *
     * @param queryRequest
     * @return
     */
    public String queryDatabaseType(ChatQueryRequest queryRequest) {
        // Query schema information
        DataResult<DataSource> dataResult = dataSourceService.queryById(queryRequest.getDataSourceId());
        String dataSourceType = dataResult.getData().getType();
        if (StringUtils.isBlank(dataSourceType)) {
            dataSourceType = "MYSQL";
        }
        return dataSourceType;
    }

    public String mappingDatabaseSchema(ChatQueryRequest queryRequest) {
        String properties = "";
        String apiKey = getApiKey();
        if (StringUtils.isNotBlank(apiKey)) {
            boolean res = gatewayClientService.checkInWhite(new WhiteListRequest(apiKey, WhiteListTypeEnum.VECTOR.getCode())).getData();
            if (res) {
//                properties = queryDatabaseSchema(queryRequest) + querySchemaByEs(queryRequest);
                properties = queryDatabaseSchema(queryRequest);
            }
        }
        return properties;
    }

    /**
     * query database schema
     *
     * @param queryRequest
     * @return
     * @throws IOException
     */
    public String queryDatabaseSchema(ChatQueryRequest queryRequest) {
        // request embedding
        FastChatEmbeddingResponse response = distributeAIEmbedding(queryRequest.getMessage());
        List<List<BigDecimal>> contentVector = new ArrayList<>();
        if (Objects.isNull(response) || CollectionUtils.isEmpty(response.getData())) {
            return "";
        }
        contentVector.add(response.getData().get(0).getEmbedding());

        // search embedding
        TableSchemaRequest tableSchemaRequest = new TableSchemaRequest();
        tableSchemaRequest.setSchemaVector(contentVector);
        tableSchemaRequest.setDataSourceId(queryRequest.getDataSourceId());
        tableSchemaRequest.setDatabaseName(queryRequest.getDatabaseName());
        tableSchemaRequest.setDataSourceSchema(queryRequest.getSchemaName());
        ConfigService configService = ApplicationContextUtil.getBean(ConfigService.class);
        Config keyConfig = configService.find(Chat2dbAIClient.CHAT2DB_OPENAI_KEY).getData();
        if (Objects.isNull(keyConfig) || StringUtils.isBlank(keyConfig.getContent())) {
            return "";
        }
        tableSchemaRequest.setApiKey(keyConfig.getContent());
        try {
            DataResult<TableSchemaResponse> result = gatewayClientService.schemaVectorSearch(tableSchemaRequest);
            List<String> schemas = Lists.newArrayList();
            if (Objects.nonNull(result.getData()) && CollectionUtils.isNotEmpty(result.getData().getTableSchemas())) {
                for(TableSchema data: result.getData().getTableSchemas()){
                    schemas.add(data.getTableSchema());
                }
            }
            if (CollectionUtils.isEmpty(schemas)) {
                return "";
            }
            String res = JSON.toJSONString(schemas);
            log.info("search vector result:{}", res);
            return res;
        } catch (Exception exception) {
            log.error("query table error, do nothing");
            return "";
        }
    }

    /**
     * query database schema
     *
     * @param queryRequest
     * @return
     * @throws IOException
     */
    public String querySchemaByEs(ChatQueryRequest queryRequest) {
        // search embedding
        EsTableSchemaRequest tableSchemaRequest = new EsTableSchemaRequest();
        tableSchemaRequest.setSearchKey(queryRequest.getMessage());
        tableSchemaRequest.setDataSourceId(queryRequest.getDataSourceId());
        tableSchemaRequest.setDatabaseName(queryRequest.getDatabaseName());
        tableSchemaRequest.setSchemaName(queryRequest.getSchemaName());
        ConfigService configService = ApplicationContextUtil.getBean(ConfigService.class);
        Config keyConfig = configService.find(Chat2dbAIClient.CHAT2DB_OPENAI_KEY).getData();
        if (Objects.isNull(keyConfig) || StringUtils.isBlank(keyConfig.getContent())) {
            return "";
        }
        tableSchemaRequest.setApiKey(keyConfig.getContent());
        try {
            DataResult<EsTableSchemaResponse> result = gatewayClientService.schemaEsSearch(tableSchemaRequest);
            List<String> schemas = Lists.newArrayList();
            if (Objects.nonNull(result.getData()) && CollectionUtils.isNotEmpty(result.getData().getTableSchemas())) {
                for(EsTableSchema data: result.getData().getTableSchemas()){
                    schemas.add(data.getTableSchemaContent());
                }
            }
            if (CollectionUtils.isEmpty(schemas)) {
                return "";
            }
            String res = JSON.toJSONString(schemas);
            log.info("search es result:{}", res);
            return res;
        } catch (Exception exception) {
            log.error("query es table error, do nothing");
            return "";
        }
    }

    /**
     * distribute embedding with different AI
     *
     * @return
     */
    public FastChatEmbeddingResponse distributeAIEmbedding(String input) {
        ConfigService configService = ApplicationContextUtil.getBean(ConfigService.class);
        Config config = configService.find(RestAIClient.AI_SQL_SOURCE).getData();
        String aiSqlSource = config.getContent();
        if (Objects.isNull(aiSqlSource)) {
            return null;
        }
        AiSqlSourceEnum aiSqlSourceEnum = AiSqlSourceEnum.getByName(aiSqlSource);
        switch (Objects.requireNonNull(aiSqlSourceEnum)) {
            case CHAT2DBAI:
                return embeddingWithChat2dbAi(input);
            case FASTCHATAI:
                return embeddingWithFastChatAi(input);
        }
        return null;
    }

    /**
     * embedding with fast chat openai
     *
     * @param input
     * @return
     * @throws IOException
     */
    private FastChatEmbeddingResponse embeddingWithFastChatAi(String input) {
        FastChatEmbeddingResponse response = FastChatAIClient.getInstance().embeddings(input);
        return response;
    }

    /**
     * embedding with open ai
     *
     * @param input
     * @return
     */
    private FastChatEmbeddingResponse embeddingWithChat2dbAi(String input) {
        FastChatEmbeddingResponse embeddings = Chat2dbAIClient.getInstance().embeddings(input);
        return embeddings;
    }

}
