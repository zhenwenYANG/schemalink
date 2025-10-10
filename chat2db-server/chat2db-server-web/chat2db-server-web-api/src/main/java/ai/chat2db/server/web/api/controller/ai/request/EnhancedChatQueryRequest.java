package ai.chat2db.server.web.api.controller.ai.request;

import ai.chat2db.server.web.api.controller.ai.enums.PromptType;
import lombok.Data;

import java.util.List;

/**
 * Enhanced Chat query input parameters with smart dataset matching
 * 智能数据集匹配的增强版Chat请求
 * 
 * 【使用方式】：
 * 1. 完全自动模式（推荐）：只传 message，系统自动智能匹配最合适的数据集
 *    GET /api/ai/enhanced-chat?message=查询用户数据
 * 
 * 2. 手动指定模式：传 message + datasetId，直接使用指定的数据集
 *    GET /api/ai/enhanced-chat?message=xxx&datasetId=16
 * 
 * 3. 调优模式：传 message + matchingThreshold，调整匹配严格程度
 *    GET /api/ai/enhanced-chat?message=xxx&matchingThreshold=0.5
 * 
 * @author chat2db
 * @version EnhancedChatQueryRequest.java, v 1.0 2024-01-01
 */
@Data
public class EnhancedChatQueryRequest {

    /**
     * 用户输入的消息内容 - 必需参数
     */
    private String message;

    /**
     * SQL功能类型
     * @see PromptType
     */
    private String promptType;

    /**
     * 目标SQL数据类型
     * @see ai.chat2db.server.domain.support.enums.DbTypeEnum
     */
    private String destSqlType;

    /**
     * 更多备注：如需求或限制等
     */
    private String ext;

    /**
     * 智能匹配的上下文信息（可选）
     * 用于提高数据集匹配的准确性
     */
    private List<String> contextKeywords;

    /**
     * 手动指定的数据集ID（可选）
     * 如果指定，则直接使用该数据集，不进行智能匹配
     */
    private Long datasetId;

    /**
     * 手动指定的数据源ID（可选）
     * 通常配合 datasetId 使用
     */
    private Long dataSourceId;

    /**
     * 是否启用智能数据集匹配（已废弃，保留仅为兼容性）
     * 注意：当未指定 datasetId 时，系统会自动启用智能匹配，无论此参数值如何
     * 如果已指定 datasetId，则直接使用指定的数据集，此参数无效
     */
    @Deprecated
    private Boolean enableSmartMatching = true;

    /**
     * 匹配阈值，用于标记匹配质量级别
     * 范围0.0-1.0，默认0.3
     * 
     * 注意：这是一个软阈值，不会过滤结果。即使匹配分数低于阈值，
     * 系统仍会返回得分最高的数据集，只是会在日志中标记匹配质量：
     * - score >= threshold: 高质量匹配 ✅
     * - threshold/2 <= score < threshold: 中等质量匹配 ⚠️
     * - score < threshold/2: 低质量匹配 ⚠️
     */
    private Double matchingThreshold = 0.3;
}
