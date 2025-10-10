package ai.chat2db.server.web.api.controller.ai.listener;

import ai.chat2db.server.web.api.controller.ai.response.ChatCompletionResponse;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import okhttp3.Response;
import okhttp3.sse.EventSource;
import okhttp3.sse.EventSourceListener;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Generic text collecting listener for streaming LLM responses.
 * It aggregates text deltas into a single String result.
 */
@Slf4j
public class CollectingTextEventSourceListener extends EventSourceListener {

    private final StringBuilder buffer = new StringBuilder();
    private final CountDownLatch done = new CountDownLatch(1);
    @Getter
    private volatile Throwable error;

    @Override
    public void onOpen(EventSource eventSource, Response response) {
        log.info("CollectingTextEventSourceListener: stream opened");
    }

    @Override
    public void onEvent(EventSource eventSource, String id, String type, String data) {
        try {
            if ("[DONE]".equals(data)) {
                done.countDown();
                return;
            }
            // Try parse common ChatCompletionResponse format
            String text = null;
            try {
                ObjectMapper mapper = new ObjectMapper();
                mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
                ChatCompletionResponse completionResponse = mapper.readValue(data, ChatCompletionResponse.class);
                if (completionResponse.getChoices() != null && !completionResponse.getChoices().isEmpty()) {
                    if (completionResponse.getChoices().get(0).getDelta() != null) {
                        text = completionResponse.getChoices().get(0).getDelta().getContent();
                    } else if (completionResponse.getChoices().get(0).getText() != null) {
                        text = completionResponse.getChoices().get(0).getText();
                    }
                }
            } catch (Exception ignore) {
                // Fallback: treat as plain text chunk
                text = data;
            }
            if (text != null) {
                buffer.append(text);
            }
        } catch (Exception e) {
            error = e;
            done.countDown();
        }
    }

    @Override
    public void onClosed(EventSource eventSource) {
        done.countDown();
        log.info("CollectingTextEventSourceListener: stream closed");
    }

    @Override
    public void onFailure(EventSource eventSource, Throwable t, Response response) {
        error = t;
        done.countDown();
        log.error("CollectingTextEventSourceListener: stream failure", t);
    }

    public String awaitResult(long timeoutMs) throws InterruptedException {
        done.await(timeoutMs, TimeUnit.MILLISECONDS);
        return buffer.toString();
    }
}


