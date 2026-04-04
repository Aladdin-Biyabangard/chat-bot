package az.ingress.aichatbot.service.chat;

import az.ingress.aichatbot.ai.AIAdditionalInformationResponse;
import az.ingress.aichatbot.ai.AIApplicationFormRequest;
import az.ingress.aichatbot.ai.AICourseInfoResponseServiceTemplate;
import az.ingress.aichatbot.client.openai.OpenAiApiClient;
import az.ingress.aichatbot.client.openai.OpenAiChatResponseParser;
import az.ingress.aichatbot.dao.entity.ApplicationChatHistoryEntity;
import az.ingress.aichatbot.dao.repository.ApplicationChatHistoryRepository;
import az.ingress.aichatbot.service.ai.ChatSideEffectsService;
import az.ingress.aichatbot.service.ai.DocumentRetrievalService;
import az.ingress.aichatbot.service.ai.MultilingualRetrievalHints;
import az.ingress.aichatbot.util.DocumentFormattedContentJoiner;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

import static java.util.Collections.reverse;

@Service
@Slf4j
@RequiredArgsConstructor
public class AiApplicationFormResponder {

    private final AICourseInfoResponseServiceTemplate aICourseInfoResponseServiceTemplate;
    private final AIAdditionalInformationResponse aIAdditionalInformationResponse;
    private final ApplicationChatHistoryRepository chatHistoryRepository;
    private final DocumentRetrievalService documentRetrievalService;
    private final ChatSideEffectsService chatSideEffectsService;
    private final Executor chatExecutor;
    private final OpenAiApiClient openAiApiClient;
    private final OpenAiChatResponseParser openAiChatResponseParser;
    private final ObjectMapper objectMapper;

    @Value("${openai.model:gpt-4o-mini}")
    private String model;

    public String chatBot(AIApplicationFormRequest request) throws IOException, InterruptedException {
        String requestBody = buildRequestBody(request);
        String responseBody = openAiApiClient.postChatCompletions(requestBody);
        String response = openAiChatResponseParser.extractAssistantContent(responseBody);
        chatSideEffectsService.persistUserChat(request, response);
        return response;
    }

    private String buildRequestBody(AIApplicationFormRequest request) throws JsonProcessingException {
        CompletableFuture<String> promptFuture = CompletableFuture.supplyAsync(
                () -> choosePromptOption(request),
                chatExecutor
        );
        CompletableFuture<List<ApplicationChatHistoryEntity>> historyFuture = CompletableFuture.supplyAsync(
                () -> loadHistoryForUser(request.getUserId()),
                chatExecutor
        );

        CompletableFuture.allOf(promptFuture, historyFuture).join();

        String content = promptFuture.join();
        List<ApplicationChatHistoryEntity> history = historyFuture.join();
        log.info("ActionLog.AiApplicationFormResponder.buildRequestBody.PROMPT_AND_HISTORY_READY historySize={}",
                history != null ? history.size() : 0);
        Map<String, Object> payload = buildOpenAiPayload(history, content);
        return objectMapper.writeValueAsString(payload);
    }

    private List<ApplicationChatHistoryEntity> loadHistoryForUser(String userId) {
        if (userId == null || userId.isBlank()) {
            log.info("ActionLog.AiApplicationFormResponder.loadHistoryForUser.SKIPPED blank userId");
            return List.of();
        }
        List<ApplicationChatHistoryEntity> lastMessages =
                chatHistoryRepository.findTop5ByUserIdOrderByCreatedAtDesc(userId);
        reverse(lastMessages);
        log.info("ActionLog.AiApplicationFormResponder.loadHistoryForUser.SUCCESS userId={} rowCount={}",
                userId, lastMessages.size());
        return lastMessages;
    }

    public Map<String, Object> buildOpenAiPayload(List<ApplicationChatHistoryEntity> history, String prompt) {
        List<Map<String, String>> messages = new ArrayList<>();

        if (history != null) {
            for (ApplicationChatHistoryEntity h : history) {
                messages.add(Map.of("role", "user", "content", h.getUserMessage()));
                messages.add(Map.of("role", "assistant", "content", h.getBotResponse()));
            }
        }

        messages.add(Map.of("role", "user", "content", prompt));
        return Map.of(
                "model", model,
                "messages", messages
        );
    }

    public String choosePromptOption(AIApplicationFormRequest request) {

        var courseId = request.getCourseId();
        boolean hasQuestion = hasNonBlankCustomMessage(request);
        if (courseId != null && !hasQuestion) {
            return promptWithCourseId(courseId, request.getLanguage());
        }
        if (courseId != null) {
            return promptWithCourseIdAndQuestion(courseId, request);
        }

        if (hasQuestion) {
            return promptWithQuestion(request);
        }
        throw new IllegalStateException("Unsupported prompt combination: need courseId and/or customMessage");
    }

    private static boolean hasNonBlankCustomMessage(AIApplicationFormRequest request) {
        String m = request.getCustomMessage();
        return m != null && !m.isBlank();
    }

    private String promptWithCourseId(String courseId, String userLanguage) {
        String scopedCourseId = MultilingualRetrievalHints.alignCourseIdWithPreferredLanguage(courseId, userLanguage);

        Map<String, Object> filter = Map.of("courseId", scopedCourseId);
        String embeddingQuery = MultilingualRetrievalHints.fullCourseRetrievalQuery(userLanguage);
        var courseDocs = documentRetrievalService.findSimilarDocumentsWithFilters(
                embeddingQuery, filter, 16, 0.5);

        var context = DocumentFormattedContentJoiner.joinNewline(courseDocs);
        log.info("ActionLog.AiApplicationFormResponder.promptWithCourseId.SUCCESS courseId={}", scopedCourseId);
        String languageRule = MultilingualRetrievalHints.answerLanguageRuleFromRequestLanguage(userLanguage);
        return aICourseInfoResponseServiceTemplate.buildPrompt(context, null, languageRule);
    }

    private String promptWithCourseIdAndQuestion(String courseId, AIApplicationFormRequest request) {
        var courseIdVariants = MultilingualRetrievalHints.courseIdVariantsForMultilingualRetrieval(courseId);
        Map<String, Object> filter = courseIdVariants.isEmpty()
                ? null
                : Map.of("courseId", courseIdVariants);
        var courseDocs = documentRetrievalService.findSimilarDocumentsWithFilters(
                request.getCustomMessage(), filter, 12, 0.55);

        var context = DocumentFormattedContentJoiner.joinNewline(courseDocs);
        String languageRule = MultilingualRetrievalHints.answerLanguageRuleAzEnRuFromQuestionText(request.getCustomMessage());
        return aIAdditionalInformationResponse.buildPrompt(context, request.getCustomMessage(), languageRule);
    }

    private String promptWithQuestion(AIApplicationFormRequest request) {
        String query = request.getCustomMessage();
        int primaryTopK = 20;
        double primaryThreshold = 0.55;

        var courseDocs = documentRetrievalService.findSimilarDocumentsWithFilters(
                query, null, primaryTopK, primaryThreshold);
        if (courseDocs.isEmpty()) {
            courseDocs = documentRetrievalService.findSimilarDocumentsWithFilters(
                    query, null, primaryTopK, 0.38);
        }
        if (courseDocs.isEmpty()) {
            courseDocs = documentRetrievalService.findSimilarDocumentsWithFilters(
                    query, null, 36, 0.30);
        }

        log.info("ActionLog.AiApplicationFormResponder.promptWithQuestion.DOCS_RETRIEVED docCount={}", courseDocs.size());
        var context = DocumentFormattedContentJoiner.joinNewline(courseDocs);
        String languageRule = MultilingualRetrievalHints.answerLanguageRuleAzEnRuFromQuestionText(request.getCustomMessage());
        return aIAdditionalInformationResponse.buildPrompt(context, request.getCustomMessage(), languageRule);
    }
}
