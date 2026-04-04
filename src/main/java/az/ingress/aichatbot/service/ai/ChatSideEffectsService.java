package az.ingress.aichatbot.service.ai;

import az.ingress.aichatbot.ai.AIApplicationFormRequest;
import az.ingress.aichatbot.dao.entity.ApplicationChatHistoryEntity;
import az.ingress.aichatbot.dao.repository.ApplicationChatHistoryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Cavab qayıtdıqdan sonra işlənir — HTTP müddətinə təsir etmir.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ChatSideEffectsService {

    private final ApplicationChatHistoryRepository chatHistoryRepository;
    private final DocumentIndexer indexer;

    @Async("backgroundExecutor")
    public void persistUserChat(AIApplicationFormRequest request, String aiResponse) {
        if (request == null) {
            log.warn("ActionLog.ChatSideEffectsService.persistUserChat.SKIPPED request is null");
            return;
        }
        String userId = request.getUserId();
        String courseId = request.getCourseId();
        log.info("ActionLog.ChatSideEffectsService.persistUserChat.STARTED userId={} courseId={}", userId, courseId);
        try {
            // --- 2a. Save in DB ---
            chatHistoryRepository.save(
                    ApplicationChatHistoryEntity.builder()
                            .userId(request.getUserId())
                            .userMessage(safe(request.getCustomMessage()))
                            .botResponse(safe(aiResponse))
                            .courseId(request.getCourseId())
                            .build()
            );
            log.info("ActionLog.ChatSideEffectsService.persistUserChat.DB_SAVE_SUCCESS userId={} courseId={}", userId, courseId);

            // --- 2b. Vector index only when courseId is set (required metadata for all indexed points) ---
            if (courseId != null && !courseId.isBlank()) {
                Map<String, Object> metadata = new HashMap<>();
                if (userId != null) {
                    metadata.put("userId", safe(request.getUserId()));
                }
                metadata.put("courseId", courseId.strip());
                metadata.put("type", "user_message");

                var doc = new Document(
                        safe(request.getCustomMessage()) + " " + safe(aiResponse),
                        metadata
                );

                indexer.indexDocuments(List.of(doc));
            } else {
                log.info("ActionLog.ChatSideEffectsService.persistUserChat.VECTOR_SKIPPED no courseId userId={}", userId);
            }
            log.info("ActionLog.ChatSideEffectsService.persistUserChat.SUCCESS userId={} courseId={}", userId, courseId);
        } catch (Exception e) {
            log.error("ActionLog.ChatSideEffectsService.persistUserChat.FAILED userId={} courseId={}", userId, courseId, e);
        }
    }

    private String safe(String s) {
        return s != null ? s : "";
    }
}
