package ai.chat2db.server.web.api.controller.ai.tongyi.interceptor;

import cn.hutool.http.ContentType;
import cn.hutool.http.Header;
import lombok.Getter;
import okhttp3.Interceptor;
import okhttp3.Request;
import okhttp3.Response;

import java.io.IOException;

/**
 * Tongyi API authorization interceptor
 *
 * @author ai-assistant
 */
@Getter
public class TongyiHeaderAuthorizationInterceptor implements Interceptor {

    private String apiKey;

    public TongyiHeaderAuthorizationInterceptor(String apiKey) {
        this.apiKey = apiKey;
    }

    @Override
    public Response intercept(Chain chain) throws IOException {
        Request original = chain.request();
        Request request = original.newBuilder()
                .header(Header.AUTHORIZATION.getValue(), "Bearer " + apiKey)
                .header(Header.CONTENT_TYPE.getValue(), ContentType.JSON.getValue())
                .header("Accept", "text/event-stream")
                .method(original.method(), original.body())
                .build();
        return chain.proceed(request);
    }
}
