package az.ingress.aichatbot.client.openai;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

@Slf4j
@Component
public class OpenAiApiClient {

    private static final String CHAT_COMPLETIONS_URL = "https://api.openai.com/v1/chat/completions";

    private final HttpClient httpClient = HttpClient.newHttpClient();

    @Value("${openai.api.key}")
    private String apiKey;

    public String postChatCompletions(String jsonBody) throws IOException, InterruptedException {
        log.info("ActionLog.OpenAiApiClient.postChatCompletions.STARTED");
        HttpRequest httpRequest = HttpRequest.newBuilder()
                .uri(URI.create(CHAT_COMPLETIONS_URL))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                .build();

        HttpResponse<String> response =
                httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());

        int status = response.statusCode();
        if (status >= 400) {
            log.error("ActionLog.OpenAiApiClient.postChatCompletions.HTTP_ERROR status={} bodySnippet={}",
                    status, response.body() != null && response.body().length() > 200
                            ? response.body().substring(0, 200) + "..."
                            : response.body());
        } else {
            log.info("ActionLog.OpenAiApiClient.postChatCompletions.SUCCESS status={}", status);
        }
        return response.body();
    }
}
