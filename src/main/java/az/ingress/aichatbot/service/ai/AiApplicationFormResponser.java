package az.ingress.aichatbot.service.ai;

import az.ingress.aichatbot.ai.AIAdditionalInformationResponse;
import az.ingress.aichatbot.ai.AIApplicationFormRequest;
import az.ingress.aichatbot.ai.AICourseInfoResponseServiceTemplate;
import az.ingress.aichatbot.dao.entity.ApplicationChatHistoryEntity;
import az.ingress.aichatbot.dao.repository.ApplicationChatHistoryRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.stream.Collectors;

import static java.util.Collections.reverse;

@Service
@Slf4j
public class AiApplicationFormResponser {

    private final AICourseInfoResponseServiceTemplate aICourseInfoResponseServiceTemplate;
    private final AIAdditionalInformationResponse aIAdditionalInformationResponse;
    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper mapper = new ObjectMapper();
    private final ApplicationChatHistoryRepository chatHistoryRepository;
    private final DocumentRetrievalService documentRetrievalService;
    private final ChatSideEffectsService chatSideEffectsService;
    private final Executor chatExecutor;

    public AiApplicationFormResponser(
            AICourseInfoResponseServiceTemplate aICourseInfoResponseServiceTemplate,
            AIAdditionalInformationResponse aIAdditionalInformationResponse,
            ApplicationChatHistoryRepository chatHistoryRepository,
            DocumentRetrievalService documentRetrievalService,
            ChatSideEffectsService chatSideEffectsService,
            @Qualifier("chatExecutor") Executor chatExecutor) {
        this.aICourseInfoResponseServiceTemplate = aICourseInfoResponseServiceTemplate;
        this.aIAdditionalInformationResponse = aIAdditionalInformationResponse;
        this.chatHistoryRepository = chatHistoryRepository;
        this.documentRetrievalService = documentRetrievalService;
        this.chatSideEffectsService = chatSideEffectsService;
        this.chatExecutor = chatExecutor;
    }

    @Value("${openai.api.key}")
    private String apiKey;

    @Value("${openai.model:gpt-4o-mini}")
    private String model;

    public String chatBot(AIApplicationFormRequest request) throws IOException, InterruptedException {


        try {
            String requestBody = buildRequestBody(request);

            log.info("ActionLog.AiApplicationFormResponser.chatBot.REQUEST_BODY_READY");
            String responseBody = sendRequest(requestBody);
            log.info("ActionLog.AiApplicationFormResponser.chatBot.OPENAI_HTTP_SUCCESS");
            String response = extractContent(responseBody);
            log.info("ActionLog.AiApplicationFormResponser.chatBot.RESPONSE_PARSED");
            chatSideEffectsService.persistUserChat(request, response);
            log.info("ActionLog.AiApplicationFormResponser.chatBot.SUCCESS courseId={} userId={}",
                    request.getCourseId(), request.getUserId());

            return response;
        } catch (Exception e) {
            log.error("ActionLog.AiApplicationFormResponser.chatBot.FAILED courseId={} userId={}",
                    request.getCourseId(), request.getUserId(), e);
            throw e;
        }
    }

    /**
     * Prompt (Qdrant + şablon) və DB-dən son mesajlar eyni vaxtda hazırlanır.
     */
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
        log.info("ActionLog.AiApplicationFormResponser.buildRequestBody.PROMPT_AND_HISTORY_READY historySize={}",
                history != null ? history.size() : 0);
        Map<String, Object> payload = buildOpenAiPayload(history, content);
        return mapper.writeValueAsString(payload);
    }

    private List<ApplicationChatHistoryEntity> loadHistoryForUser(String userId) {
        if (userId == null || userId.isBlank()) {
            log.info("ActionLog.AiApplicationFormResponser.loadHistoryForUser.SKIPPED blank userId");
            return List.of();
        }
        List<ApplicationChatHistoryEntity> lastMessages =
                chatHistoryRepository.findTop5ByUserIdOrderByCreatedAtDesc(userId);
        reverse(lastMessages);
        log.info("ActionLog.AiApplicationFormResponser.loadHistoryForUser.SUCCESS userId={} rowCount={}",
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
            log.info("ActionLog.AiApplicationFormResponser.choosePromptOption.BRANCH courseIdOnly");
            return promptWithCourseId(courseId, request.getLanguage());
        }
        if (courseId != null) {
            log.info("ActionLog.AiApplicationFormResponser.choosePromptOption.BRANCH courseIdAndQuestion courseId={}", courseId);
            return prommptWithCourseIdAndQuestion(courseId, request);
        }

        if (hasQuestion) {
            log.info("ActionLog.AiApplicationFormResponser.choosePromptOption.BRANCH questionOnly");
            return promptWithQuestion(request);
        }
        log.error("ActionLog.AiApplicationFormResponser.choosePromptOption.FAILED unsupported combination courseId={} hasCustomMessage={}",
                courseId, hasQuestion);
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

        var context = replaceDocsTostring(courseDocs);
        log.info("ActionLog.AiApplicationFormResponser.promptWithCourseId.SUCCESS courseId={}", scopedCourseId);
        String languageRule = MultilingualRetrievalHints.answerLanguageRuleFromRequestLanguage(userLanguage);
        return aICourseInfoResponseServiceTemplate.buildPrompt(context, null, languageRule);
    }

    /**
     * Sual olduqda kursun bütün dil variantları üzrə axtarış (tək {@code -az}/{@code -ru} sətirinə bağlamaq olmaz);
     * cavab dili promptda sual mətninə görə verilir.
     */
    private String prommptWithCourseIdAndQuestion(String courseId, AIApplicationFormRequest request) {
        var courseIdVariants = MultilingualRetrievalHints.courseIdVariantsForMultilingualRetrieval(courseId);
        Map<String, Object> filter = courseIdVariants.isEmpty()
                ? null
                : Map.of("courseId", courseIdVariants);
        var courseDocs = documentRetrievalService.findSimilarDocumentsWithFilters(
                request.getCustomMessage(), filter, 12, 0.55);

        var context = replaceDocsTostring(courseDocs);
        String languageRule = MultilingualRetrievalHints.answerLanguageRuleAzEnRuFromQuestionText(request.getCustomMessage());
        return aIAdditionalInformationResponse.buildPrompt(context, request.getCustomMessage(), languageRule);
    }

    private String promptWithQuestion(AIApplicationFormRequest request) {

        var courseDocs = documentRetrievalService.findSimilarDocumentsWithFilters(request.getCustomMessage(), null, 8, 0.55);
        if (courseDocs.isEmpty()) {
            courseDocs = documentRetrievalService.findSimilarDocumentsWithFilters(request.getCustomMessage(), null, 8, 0.55);
        }

        log.info("ActionLog.AiApplicationFormResponser.promptWithQuestion.DOCS_RETRIEVED docCount={}", courseDocs.size());
        var context = replaceDocsTostring(courseDocs);
        String languageRule = MultilingualRetrievalHints.answerLanguageRuleAzEnRuFromQuestionText(request.getCustomMessage());
        return aIAdditionalInformationResponse.buildPrompt(context, request.getCustomMessage(), languageRule);
    }

    private String replaceDocsTostring(List<Document> docs) {
        return docs.stream()
                .map(Document::getFormattedContent)
                .collect(Collectors.joining("\n"));
    }

    /**
     * Qısa suallar üçün yüngül genişləndirmə — istifadəçi dilinə uyğun açar ifadələr (indeksdə həmin dildəki kurs sətri).
     */
//    private String buildSearchQueryFromUserQuestion(AIApplicationFormRequest request) {
//        String q = request.getCustomMessage();
//        if (q == null) {
//            return "";
//        }
//        q = q.trim();
//        if (q.isEmpty()) {
//            return "";
//        }
//        return q;
//    }
    private String extractContent(String responseBody) throws JsonProcessingException {
        Map<String, Object> json =
                mapper.readValue(responseBody, Map.class);

        if (!json.containsKey("choices")) {
            log.error("ActionLog.AiApplicationFormResponser.extractContent.FAILED missing choices bodySnippet={}",
                    responseBody != null && responseBody.length() > 300 ? responseBody.substring(0, 300) + "..." : responseBody);
            throw new RuntimeException("OpenAI cavabı `choices` daxil etmir! Cavab: " + responseBody);
        }

        List<Map<String, Object>> choices =
                (List<Map<String, Object>>) json.get("choices");

        Map<String, Object> message =
                (Map<String, Object>) choices.get(0).get("message");

        String content = ((String) message.get("content")).trim();

        return cleanResponse(content);
    }

    private String cleanResponse(String content) {
        if (content.startsWith("```")) {
            return content.replaceAll("(?s)```json|```", "").trim();
        }
        return content;
    }

    public String sendRequest(String body) throws IOException, InterruptedException {
        log.info("ActionLog.AiApplicationFormResponser.sendRequest.STARTED");
        HttpRequest httpRequest = HttpRequest.newBuilder()
                .uri(URI.create("https://api.openai.com/v1/chat/completions"))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        HttpResponse<String> response =
                httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());

        int status = response.statusCode();
        if (status >= 400) {
            log.error("ActionLog.AiApplicationFormResponser.sendRequest.HTTP_ERROR status={} bodySnippet={}",
                    status, response.body() != null && response.body().length() > 200
                            ? response.body().substring(0, 200) + "..."
                            : response.body());
        } else {
            log.info("ActionLog.AiApplicationFormResponser.sendRequest.SUCCESS status={}", status);
        }
        return response.body();
    }
}
