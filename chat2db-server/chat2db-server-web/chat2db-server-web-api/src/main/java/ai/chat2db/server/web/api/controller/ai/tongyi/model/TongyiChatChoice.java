package ai.chat2db.server.web.api.controller.ai.tongyi.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

/**
 * Represents a single choice from a Tongyi Chat completions response
 */
@Data
public class TongyiChatChoice {

    /*
     * The message content
     */
    @JsonProperty(value = "message")
    private TongyiChatResponseMessage message;

    /*
     * The delta content for streaming
     */
    @JsonProperty(value = "delta")
    private TongyiChatResponseMessage delta;

    /*
     * Reason for finishing
     */
    @JsonProperty(value = "finish_reason")
    private String finishReason;

    /*
     * Index of this choice
     */
    @JsonProperty(value = "index")
    private Integer index;
}
