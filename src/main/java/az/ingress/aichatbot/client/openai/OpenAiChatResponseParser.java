package az.ingress.aichatbot.client.openai;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class OpenAiChatResponseParser {

    private final ObjectMapper objectMapper;

    @SuppressWarnings("unchecked")
    public String extractAssistantContent(String responseBody) throws JsonProcessingException {
        Map<String, Object> json =
                objectMapper.readValue(responseBody, Map.class);

        if (!json.containsKey("choices")) {
            log.error("ActionLog.OpenAiChatResponseParser.extractAssistantContent.FAILED missing choices bodySnippet={}",
                    responseBody != null && responseBody.length() > 300 ? responseBody.substring(0, 300) + "..." : responseBody);
            throw new RuntimeException("OpenAI cavabı `choices` daxil etmir! Cavab: " + responseBody);
        }

        List<Map<String, Object>> choices =
                (List<Map<String, Object>>) json.get("choices");

        Map<String, Object> message =
                (Map<String, Object>) choices.get(0).get("message");

        String content = ((String) message.get("content")).trim();

        return stripMarkdownCodeFence(content);
    }

    private static String stripMarkdownCodeFence(String content) {
        if (content.startsWith("```")) {
            return content.replaceAll("(?s)```json|```", "").trim();
        }
        return content;
    }
}
