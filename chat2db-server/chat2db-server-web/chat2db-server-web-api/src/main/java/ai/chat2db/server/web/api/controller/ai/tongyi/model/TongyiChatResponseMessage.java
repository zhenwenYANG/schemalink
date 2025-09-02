package ai.chat2db.server.web.api.controller.ai.tongyi.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

/**
 * Represents a message in a Tongyi Chat completions response
 */
@Data
public class TongyiChatResponseMessage {

    /*
     * The role of the message (e.g., "assistant")
     */
    @JsonProperty(value = "role")
    private String role;

    /*
     * The content of the message
     */
    @JsonProperty(value = "content")
    private String content;
}
