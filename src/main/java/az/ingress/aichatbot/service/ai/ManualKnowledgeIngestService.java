package az.ingress.aichatbot.service.ai;

import az.ingress.aichatbot.model.ManualKnowledgeIngestRequest;
import az.ingress.aichatbot.model.ManualKnowledgeItem;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class ManualKnowledgeIngestService {

    private static final int MAX_ITEMS = 100;
    private static final int MAX_TEXT_LEN = 32_000;

    private final VectorStore vectorStore;

    public int ingest(ManualKnowledgeIngestRequest request) {
        if (request == null || request.getItems() == null || request.getItems().isEmpty()) {
            throw new IllegalArgumentException("items must not be empty");
        }
        if (request.getItems().size() > MAX_ITEMS) {
            throw new IllegalArgumentException("At most " + MAX_ITEMS + " items per request");
        }

        List<Document> docs = new ArrayList<>();
        for (int i = 0; i < request.getItems().size(); i++) {
            ManualKnowledgeItem item = request.getItems().get(i);
            docs.add(toDocument(item, i));
        }

        log.info("ActionLog.ManualKnowledgeIngestService.ingest.STARTED count={}", docs.size());
        vectorStore.add(docs);
        log.info("ActionLog.ManualKnowledgeIngestService.ingest.SUCCESS count={}", docs.size());
        return docs.size();
    }

    private Document toDocument(ManualKnowledgeItem item, int index) {
        if (item == null) {
            throw new IllegalArgumentException("items[" + index + "] is null");
        }

        String content = item.getContent() != null ? item.getContent().strip() : "";
        String question = item.getQuestion() != null ? item.getQuestion().strip() : "";
        String answer = item.getAnswer() != null ? item.getAnswer().strip() : "";

        boolean hasPlain = !content.isEmpty();
        boolean hasQa = !question.isEmpty() && !answer.isEmpty();
        boolean partialQa = (!question.isEmpty() ^ !answer.isEmpty());

        if (partialQa) {
            throw new IllegalArgumentException(
                    "items[" + index + "]: provide both question and answer, or use content only");
        }
        if (hasPlain && hasQa) {
            throw new IllegalArgumentException(
                    "items[" + index + "]: use either content or question+answer, not both");
        }
        if (!hasPlain && !hasQa) {
            throw new IllegalArgumentException(
                    "items[" + index + "]: set content, or question and answer");
        }

        String text = hasQa ? "Question: " + question + " Answer: " + answer : content;
        if (text.length() > MAX_TEXT_LEN) {
            throw new IllegalArgumentException("items[" + index + "]: text exceeds " + MAX_TEXT_LEN + " characters");
        }

        Map<String, Object> meta = new HashMap<>();
        meta.put("type", hasQa ? "manual_qa" : "manual_context");
        meta.put("source", "manual_ingest");

        String courseId = item.getCourseId() != null ? item.getCourseId().strip() : "";
        if (!courseId.isEmpty()) {
            meta.put("courseId", courseId);
            meta.put("contentLang", MultilingualRetrievalHints.contentLangFromCourseId(courseId));
        }

        return new Document(text, meta);
    }
}
