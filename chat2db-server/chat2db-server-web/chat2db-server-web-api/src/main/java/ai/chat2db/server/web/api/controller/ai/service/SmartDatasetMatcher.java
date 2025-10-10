package ai.chat2db.server.web.api.controller.ai.service;

import ai.chat2db.server.domain.api.model.AiDataset;
import ai.chat2db.server.domain.api.param.AiDatasetQueryParam;
import ai.chat2db.server.domain.api.service.AiDatasetService;
import ai.chat2db.server.tools.base.wrapper.result.ListResult;
import ai.chat2db.server.web.api.controller.ai.listener.CollectingTextEventSourceListener;
import ai.chat2db.server.web.api.controller.ai.openai.client.OpenAIClient;
import com.unfbx.chatgpt.entity.chat.Message;
import ai.chat2db.server.web.api.controller.ai.request.EnhancedChatQueryRequest;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.StrUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 智能数据集匹配服务
 * 
 * @author chat2db
 * @since 2024-01-01
 */
@Service
@Slf4j
public class SmartDatasetMatcher {

    @Autowired
    private AiDatasetService aiDatasetService;

    @Autowired
    private ai.chat2db.server.domain.api.service.DataSourceService dataSourceService;

    // 移除硬编码的关键词映射，改为基于实际数据集配置进行匹配

    /**
     * 智能匹配最适合的数据集
     * 从用户的所有数据集中智能选择最合适的，无需指定数据源
     * 
     * 【智能兜底策略】：
     * 1. 优先使用LLM进行语义排序
     * 2. LLM失败时使用启发式算法打分
     * 3. 即使所有分数都低于阈值，也会返回得分最高的数据集（保底策略）
     * 4. 只有在完全没有数据集时才返回null
     * 5. 过滤掉dataSourceId无效的数据集，确保返回的数据集可用
     *
     * @param request 增强版chat请求
     * @param userId 用户ID，用于查询该用户的数据集
     * @return 匹配的数据集，只有在系统中完全没有数据集时才返回null
     */
    public AiDataset findBestMatchingDataset(EnhancedChatQueryRequest request, Long userId) {
        // 当 userId 为空时，查询全量数据集以进行匹配
        List<AiDataset> candidateDatasets = (userId == null) ? getAllDatasets() : getCandidateDatasets(userId);
        if (CollectionUtil.isEmpty(candidateDatasets)) {
            log.warn("SmartDatasetMatcher: No datasets found in system for {}", 
                userId == null ? "all users" : ("userId=" + userId));
            return null;
        }

        log.info("SmartDatasetMatcher: Found {} candidate datasets for matching", candidateDatasets.size());

        // 【关键优化】过滤掉dataSourceId无效的数据集
        List<AiDataset> validDatasets = candidateDatasets.stream()
            .filter(this::isDataSourceValid)
            .collect(Collectors.toList());
        
        if (CollectionUtil.isEmpty(validDatasets)) {
            log.warn("SmartDatasetMatcher: All {} datasets have invalid dataSourceId! Please check dataset configurations.", 
                candidateDatasets.size());
            return null;
        }
        
        if (validDatasets.size() < candidateDatasets.size()) {
            log.warn("SmartDatasetMatcher: Filtered out {} datasets with invalid dataSourceId ({} valid remaining)", 
                candidateDatasets.size() - validDatasets.size(), validDatasets.size());
        }
        
        candidateDatasets = validDatasets;

        // 提取用户消息中的关键词
        List<String> messageKeywords = extractKeywordsFromMessage(request.getMessage());
        if (request.getContextKeywords() != null) {
            messageKeywords.addAll(request.getContextKeywords());
        }

        log.info("SmartDatasetMatcher: Extracted keywords from message: {}", messageKeywords);

        // 【策略1】使用LLM对候选数据集进行排序打分
        List<DatasetScore> datasetScores = rankDatasetsByLLM(candidateDatasets, request.getMessage());
        
        if (CollectionUtil.isEmpty(datasetScores)) {
            // 【策略2】回退：使用本地启发式打分
            log.info("SmartDatasetMatcher: LLM ranking unavailable, using heuristic matching");
            datasetScores = candidateDatasets.stream()
                .map(dataset -> calculateMatchingScore(dataset, messageKeywords, request.getMessage()))
                .sorted((s1, s2) -> Double.compare(s2.getScore(), s1.getScore()))
                .collect(Collectors.toList());
        }

        // 【策略3】智能兜底：总是返回得分最高的数据集
        if (CollectionUtil.isEmpty(datasetScores)) {
            // 理论上不应该到这里，但作为最后的保底
            log.warn("SmartDatasetMatcher: No scores calculated, returning first dataset as fallback");
            return candidateDatasets.get(0);
        }

        DatasetScore bestMatch = datasetScores.get(0);
        double threshold = request.getMatchingThreshold();
        
        // 记录匹配质量
        if (bestMatch.getScore() >= threshold) {
            log.info("SmartDatasetMatcher: ✅ High-quality match found! Dataset: {} (score: {:.3f} >= threshold: {:.3f}, reason: {})", 
                bestMatch.getDataset().getName(), bestMatch.getScore(), threshold, bestMatch.getReason());
        } else if (bestMatch.getScore() >= threshold * 0.5) {
            log.info("SmartDatasetMatcher: ⚠️ Medium-quality match found. Dataset: {} (score: {:.3f} < threshold: {:.3f}, reason: {}). Using it anyway as best available option.", 
                bestMatch.getDataset().getName(), bestMatch.getScore(), threshold, bestMatch.getReason());
        } else {
            log.warn("SmartDatasetMatcher: ⚠️ Low-quality match! Dataset: {} (score: {:.3f} << threshold: {:.3f}, reason: {}). This is the best available but may not be ideal for the query.", 
                bestMatch.getDataset().getName(), bestMatch.getScore(), threshold, bestMatch.getReason());
        }

        return bestMatch.getDataset();
    }

    /**
     * 通过LLM对数据集进行排序评估，返回带分数的列表（高到低）。
     * 实现：构造一个包含用户问题与候选数据集元信息的prompt，
     * 要求模型返回JSON数组：[{"id":123,"score":0.92,"reason":"..."}, ...]
     */
    private List<DatasetScore> rankDatasetsByLLM(List<AiDataset> datasets, String userQuery) {
        try {
            if (CollectionUtil.isEmpty(datasets)) { return new ArrayList<>(); }

            // 构造简要候选列表
            String candidates = datasets.stream().limit(20).map(ds -> {
                List<String> tables = ds.getTableNames();
                String tablesStr = (tables == null || tables.isEmpty()) ? "[]" : String.join(", ", tables);
                String desc = ds.getDescription() == null ? "" : ds.getDescription();
                return String.format("{id:%d, name:%s, desc:%s, tables:%s}", ds.getId(), safe(ds.getName()), safe(desc), safe(tablesStr));
            }).collect(Collectors.joining("\n"));

            String systemPrompt = "You are a ranking engine. Given a user question and a list of datasets, " +
                    "rank which dataset best matches the question based on name/description/table names. " +
                    "Return JSON array only, fields: id, score (0-1), reason. Sort by score desc.";
            String userPrompt = String.format("Question: %s\nDatasets:\n%s\nRespond as JSON array only.", userQuery, candidates);

            // 构造OpenAI消息列表
            java.util.List<Message> messages = new java.util.ArrayList<>();
            messages.add(Message.builder().role(Message.Role.SYSTEM).content(systemPrompt).build());
            messages.add(Message.builder().role(Message.Role.USER).content(userPrompt).build());

            // 用收集型listener聚合文本
            CollectingTextEventSourceListener collector = new CollectingTextEventSourceListener();
            OpenAIClient.getInstance().streamChatCompletion(messages, collector);
            String json = collector.awaitResult(8000);
            if (json == null || json.isEmpty()) { return new ArrayList<>(); }

            // 解析返回
            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            java.util.List<java.util.Map<String, Object>> arr = mapper.readValue(json, java.util.List.class);
            java.util.Map<Long, DatasetScore> id2score = new java.util.HashMap<>();
            for (java.util.Map<String, Object> o : arr) {
                Number idNum = (Number) o.get("id");
                Number s = (Number) o.get("score");
                String reason = String.valueOf(o.get("reason"));
                if (idNum != null && s != null) {
                    long id = idNum.longValue();
                    AiDataset ds = datasets.stream().filter(d -> d.getId() != null && d.getId().equals(id)).findFirst().orElse(null);
                    if (ds != null) {
                        id2score.put(id, new DatasetScore(ds, s.doubleValue(), reason));
                    }
                }
            }
            List<DatasetScore> scores = new ArrayList<>(id2score.values());
            scores.sort((a,b) -> Double.compare(b.getScore(), a.getScore()));
            return scores;
        } catch (Exception e) {
            log.warn("SmartDatasetMatcher: LLM ranking failed, fallback to heuristic. err: {}", e.getMessage());
            return new ArrayList<>();
        }
    }

    private String safe(String s) { return s == null ? "" : s.replaceAll("[\n\r]", " "); }

    /**
     * 获取用户的候选数据集列表
     * 查询指定用户的所有数据集作为候选
     */
    private List<AiDataset> getCandidateDatasets(Long userId) {
        AiDatasetQueryParam queryParam = new AiDatasetQueryParam();
        queryParam.setUserId(userId);

        try {
            ListResult<AiDataset> result = aiDatasetService.queryList(queryParam);
            if (result.success() && result.getData() != null) {
                return result.getData();
            }
        } catch (Exception e) {
            log.error("SmartDatasetMatcher: Error querying datasets for userId {}", userId, e);
        }

        return new ArrayList<>();
    }

    /**
     * 查询全量数据集
     */
    private List<AiDataset> getAllDatasets() {
        AiDatasetQueryParam queryParam = new AiDatasetQueryParam();
        try {
            ListResult<AiDataset> result = aiDatasetService.queryList(queryParam);
            if (result.success() && result.getData() != null) {
                return result.getData();
            }
        } catch (Exception e) {
            log.error("SmartDatasetMatcher: Error querying all datasets", e);
        }
        return new ArrayList<>();
    }

    /**
     * 验证数据集的数据源是否有效
     * 
     * @param dataset 数据集
     * @return true if valid, false otherwise
     */
    private boolean isDataSourceValid(AiDataset dataset) {
        if (dataset == null) {
            return false;
        }
        
        Long dataSourceId = dataset.getDataSourceId();
        if (dataSourceId == null) {
            log.debug("SmartDatasetMatcher: Dataset {} has null dataSourceId", dataset.getId());
            return false;
        }
        
        try {
            var result = dataSourceService.queryById(dataSourceId);
            boolean isValid = result.success() && result.getData() != null;
            
            if (!isValid) {
                log.debug("SmartDatasetMatcher: Dataset {} (dataSourceId={}) is invalid - dataSource not found or query failed", 
                    dataset.getName(), dataSourceId);
            }
            
            return isValid;
        } catch (Exception e) {
            log.debug("SmartDatasetMatcher: Error validating dataSourceId {} for dataset {}: {}", 
                dataSourceId, dataset.getName(), e.getMessage());
            return false;
        }
    }

    /**
     * 从消息中提取关键词
     * 
     * 【优化策略】：
     * 1. 提取完整词（中英文）
     * 2. 过滤常见停用词
     * 3. 保留有意义的短语
     * 4. 提取数字和特殊标识符
     */
    private List<String> extractKeywordsFromMessage(String message) {
        if (StringUtils.isBlank(message)) {
            return new ArrayList<>();
        }

        List<String> keywords = new ArrayList<>();
        
        // 常见停用词（扩展版）
        Set<String> stopWords = new HashSet<>(Arrays.asList(
            "的", "了", "和", "是", "在", "我", "有", "个", "这", "那", "你", "他", "她", "它",
            "我们", "你们", "他们", "什么", "怎么", "如何", "为什么", "哪个", "哪些", "吗", "吧", "呢",
            "a", "an", "the", "is", "are", "was", "were", "be", "been", "being",
            "have", "has", "had", "do", "does", "did", "will", "would", "could", "should",
            "can", "may", "might", "must", "to", "of", "in", "on", "at", "by", "for",
            "with", "from", "as", "or", "but", "and", "not", "this", "that", "these", "those",
            "查询", "显示", "查看", "获取", "帮我", "请", "一下", "给我"
        ));
        
        // 1. 提取完整词语（中英文、数字）
        String[] words = message.replaceAll("[\\p{Punct}&&[^\\u4e00-\\u9fa5_]]+", " ").split("\\s+");
        for (String word : words) {
            String trimmed = word.trim();
            if (StringUtils.isNotBlank(trimmed) && trimmed.length() >= 2) {
                String lower = trimmed.toLowerCase();
                // 过滤停用词
                if (!stopWords.contains(lower) && !stopWords.contains(trimmed)) {
                    keywords.add(trimmed);
                }
            }
        }
        
        // 2. 提取数字（可能是表名、ID等）
        Pattern numberPattern = Pattern.compile("\\d+");
        java.util.regex.Matcher numberMatcher = numberPattern.matcher(message);
        while (numberMatcher.find()) {
            String num = numberMatcher.group();
            if (num.length() <= 6) { // 避免太长的数字
                keywords.add(num);
            }
        }
        
        // 3. 提取英文标识符（驼峰、下划线等）
        Pattern identifierPattern = Pattern.compile("[a-zA-Z][a-zA-Z0-9_]*");
        java.util.regex.Matcher identifierMatcher = identifierPattern.matcher(message);
        while (identifierMatcher.find()) {
            String identifier = identifierMatcher.group();
            if (identifier.length() >= 2 && !stopWords.contains(identifier.toLowerCase())) {
                keywords.add(identifier);
            }
        }
        
        // 4. 提取中文短语（2-4个字）
        Pattern chinesePattern = Pattern.compile("[\\u4e00-\\u9fa5]{2,4}");
        java.util.regex.Matcher chineseMatcher = chinesePattern.matcher(message);
        while (chineseMatcher.find()) {
            String phrase = chineseMatcher.group();
            if (!stopWords.contains(phrase)) {
                keywords.add(phrase);
            }
        }

        // 去重并返回
        return keywords.stream()
            .distinct()
            .filter(kw -> kw.length() >= 2 && kw.length() <= 50) // 长度限制
            .collect(Collectors.toList());
    }

    /**
     * 计算数据集匹配分数 - 基于实际数据集配置
     * 
     * 【优化的打分策略】：
     * 1. 多维度评分：名称、描述、表名三个维度综合打分
     * 2. 基础分机制：每个数据集至少有0.1的基础分，确保有候选
     * 3. 权重优化：描述权重最高(0.5)，因为描述通常包含最多语义信息
     */
    private DatasetScore calculateMatchingScore(AiDataset dataset, List<String> keywords, String originalMessage) {
        double score = 0.1;  // 基础分，确保所有数据集都有最低分数
        List<String> reasons = new ArrayList<>();
        
        reasons.add("base(0.1)");

        // 1. 数据集名称匹配 (权重: 0.3)
        double nameScore = calculateNameMatchScore(dataset.getName(), keywords, originalMessage);
        score += nameScore * 0.3;
        if (nameScore > 0) {
            reasons.add(String.format("name_match(%.2f)", nameScore));
        }

        // 2. 数据集描述匹配 (权重: 0.5) - 最重要的维度
        double descScore = calculateDescriptionMatchScore(dataset.getDescription(), keywords, originalMessage);
        score += descScore * 0.5;
        if (descScore > 0) {
            reasons.add(String.format("desc_match(%.2f)", descScore));
        }

        // 3. 表名匹配 (权重: 0.2) - 基于实际配置的表名
        double tableScore = calculateTableMatchScore(dataset.getTableNames(), keywords, originalMessage);
        score += tableScore * 0.2;
        if (tableScore > 0) {
            reasons.add(String.format("table_match(%.2f)", tableScore));
        }
        
        // 4. 如果数据集包含详细信息，给予额外奖励
        if (StringUtils.isNotBlank(dataset.getDescription()) && dataset.getDescription().length() > 10) {
            score += 0.05;
            reasons.add("has_desc(+0.05)");
        }
        
        if (!CollectionUtil.isEmpty(dataset.getTableNames())) {
            score += 0.05;
            reasons.add("has_tables(+0.05)");
        }

        // 确保分数在[0.1, 1.0]范围内
        score = Math.min(1.0, Math.max(0.1, score));

        return new DatasetScore(dataset, score, String.join(", ", reasons));
    }

    /**
     * 计算名称匹配分数 - 基于字符串相似度
     * 
     * 【优化策略】：
     * 1. 完全匹配或包含关键词：高分(0.9+)
     * 2. 部分匹配：中等分(0.5-0.8)
     * 3. 字符级相似度：兜底分(基于字符重叠率)
     */
    private double calculateNameMatchScore(String datasetName, List<String> keywords, String originalMessage) {
        if (StringUtils.isBlank(datasetName)) {
            return 0.0;
        }

        double maxScore = 0.0;
        String nameLower = datasetName.toLowerCase();
        String msgLower = originalMessage.toLowerCase();

        // 1. 完全匹配 - 最高分
        if (msgLower.contains(nameLower) || nameLower.contains(msgLower)) {
            return 1.0;
        }

        // 2. 检查关键词匹配
        for (String keyword : keywords) {
            String kwLower = keyword.toLowerCase();
            if (nameLower.contains(kwLower)) {
                // 完整关键词匹配
                maxScore = Math.max(maxScore, 0.9);
            } else if (kwLower.length() >= 3) {
                // 部分匹配（至少3个字符）
                for (int i = 0; i <= kwLower.length() - 3; i++) {
                    String subKw = kwLower.substring(i, Math.min(i + 5, kwLower.length()));
                    if (nameLower.contains(subKw)) {
                        maxScore = Math.max(maxScore, 0.6);
                    }
                }
            }
        }

        // 3. 名称分词匹配（处理驼峰、下划线等）
        String[] nameParts = datasetName.split("(?=[A-Z])|[_\\-\\s]+");
        for (String part : nameParts) {
            if (StringUtils.isNotBlank(part) && part.length() >= 2) {
                String partLower = part.toLowerCase();
                if (msgLower.contains(partLower)) {
                    maxScore = Math.max(maxScore, 0.7);
                }
                // 检查部分词是否匹配关键词
                for (String keyword : keywords) {
                    if (keyword.toLowerCase().contains(partLower) || partLower.contains(keyword.toLowerCase())) {
                        maxScore = Math.max(maxScore, 0.65);
                    }
                }
            }
        }

        // 4. 字符级相似度作为兜底
        if (maxScore == 0.0) {
            String[] nameChars = datasetName.split("");
            int matchCount = 0;
            for (String nameChar : nameChars) {
                if (originalMessage.contains(nameChar)) {
                    matchCount++;
                }
            }
            
            if (nameChars.length > 0) {
                double charSimilarity = (double) matchCount / nameChars.length;
                // 字符相似度至少要>0.3才给分
                if (charSimilarity > 0.3) {
                    maxScore = Math.max(maxScore, charSimilarity * 0.5);
                }
            }
        }

        return maxScore;
    }

    /**
     * 计算描述匹配分数 - 基于实际描述内容
     * 
     * 【优化策略】：
     * 1. 双向匹配：关键词→描述 + 描述→消息
     * 2. 语义相关性：多个关键词命中给予奖励
     * 3. 智能阈值：有任何匹配就给予基础分
     */
    private double calculateDescriptionMatchScore(String description, List<String> keywords, String originalMessage) {
        if (StringUtils.isBlank(description)) {
            return 0.0;
        }

        String descLower = description.toLowerCase();
        String msgLower = originalMessage.toLowerCase();

        int keywordHits = 0;
        int descTokenHits = 0;

        // 1) 关键字 → 描述（权重更高）
        for (String keyword : keywords) {
            String kwLower = keyword.toLowerCase();
            if (descLower.contains(kwLower)) {
                keywordHits++;
            } else if (kwLower.length() >= 3) {
                // 部分匹配
                for (int i = 0; i <= kwLower.length() - 3; i++) {
                    String subKw = kwLower.substring(i, Math.min(i + 4, kwLower.length()));
                    if (descLower.contains(subKw)) {
                        keywordHits += 0.5; // 部分匹配给一半分
                        break;
                    }
                }
            }
        }

        // 2) 描述词 → 消息
        String[] descTokens = description.replaceAll("[\\p{Punct}]+", " ").split("\\s+");
        for (String token : descTokens) {
            if (token.length() >= 2) {
                String tokenLower = token.toLowerCase();
                if (msgLower.contains(tokenLower)) {
                    descTokenHits++;
                }
            }
        }

        // 计算综合得分
        double score = 0.0;
        
        // 关键词命中率（更重要）
        if (keywords.size() > 0) {
            double kwRatio = keywordHits / (double) keywords.size();
            score += kwRatio * 0.7; // 关键词权重70%
        }
        
        // 描述词命中率
        if (descTokens.length > 0) {
            double descRatio = Math.min(1.0, descTokenHits / (double) Math.min(descTokens.length, 10)); // 最多考虑10个词
            score += descRatio * 0.3; // 描述词权重30%
        }

        // 奖励机制：多个关键词命中
        if (keywordHits >= 3) {
            score += 0.2; // 3个以上关键词命中，额外奖励
        } else if (keywordHits >= 2) {
            score += 0.1; // 2个关键词命中，适度奖励
        }

        // 只要有任何匹配，至少给0.3分
        if (keywordHits > 0 || descTokenHits > 0) {
            score = Math.max(score, 0.3);
        }

        return Math.min(1.0, score);
    }

    /**
     * 计算表名匹配分数 - 基于实际配置的表名
     * 
     * 【优化策略】：
     * 1. 表名完全匹配：高分
     * 2. 表名部分匹配：中等分
     * 3. 多表匹配：累积奖励
     */
    private double calculateTableMatchScore(List<String> tableNames, List<String> keywords, String originalMessage) {
        if (CollectionUtil.isEmpty(tableNames)) {
            return 0.0;
        }

        double maxScore = 0.0;
        int matchCount = 0;
        String msgLower = originalMessage.toLowerCase();
        
        for (String tableName : tableNames) {
            String tableNameLower = tableName.toLowerCase();
            double tableScore = 0.0;
            
            // 1. 完全匹配：表名出现在消息中
            if (msgLower.contains(tableNameLower)) {
                tableScore = 1.0;
                matchCount++;
            }
            
            // 2. 关键词匹配
            for (String keyword : keywords) {
                String kwLower = keyword.toLowerCase();
                if (tableNameLower.contains(kwLower)) {
                    tableScore = Math.max(tableScore, 0.8);
                    matchCount++;
                } else if (kwLower.contains(tableNameLower)) {
                    tableScore = Math.max(tableScore, 0.75);
                    matchCount++;
                }
            }
            
            // 3. 表名分词匹配（处理user_info, userInfo等格式）
            String[] tableParts = tableName.split("[_\\-\\.]|(?=[A-Z])");
            for (String part : tableParts) {
                if (StringUtils.isNotBlank(part) && part.length() >= 2) {
                    String partLower = part.toLowerCase();
                    
                    // 分词完全匹配
                    if (msgLower.contains(partLower)) {
                        tableScore = Math.max(tableScore, 0.7);
                    }
                    
                    // 分词与关键词匹配
                    for (String keyword : keywords) {
                        String kwLower = keyword.toLowerCase();
                        if (partLower.contains(kwLower) || kwLower.contains(partLower)) {
                            tableScore = Math.max(tableScore, 0.65);
                        }
                    }
                }
            }
            
            maxScore = Math.max(maxScore, tableScore);
        }

        // 多表匹配奖励
        if (matchCount >= 3) {
            maxScore = Math.min(1.0, maxScore + 0.1);
        } else if (matchCount >= 2) {
            maxScore = Math.min(1.0, maxScore + 0.05);
        }

        return maxScore;
    }

    /**
     * 数据集匹配分数结果
     */
    private static class DatasetScore {
        private final AiDataset dataset;
        private final double score;
        private final String reason;

        public DatasetScore(AiDataset dataset, double score, String reason) {
            this.dataset = dataset;
            this.score = score;
            this.reason = reason;
        }

        public AiDataset getDataset() {
            return dataset;
        }

        public double getScore() {
            return score;
        }

        public String getReason() {
            return reason;
        }
    }
}

