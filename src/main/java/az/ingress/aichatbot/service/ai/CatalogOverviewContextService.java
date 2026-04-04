package az.ingress.aichatbot.service.ai;

import az.ingress.aichatbot.client.openai.OpenAiApiClient;
import az.ingress.aichatbot.client.openai.OpenAiChatResponseParser;
import az.ingress.aichatbot.service.chat.AiApplicationFormResponder;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
/**
 * Vektor mağazasındakı mövcud kurs nöqtələrindən kataloq xülasəsi çıxarır və
 * {@code courseId} filtri ilə seçilməyən ümumi kontekst sənədləri yaradır (ümumi suallar üçün).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CatalogOverviewContextService {

    public static final String METADATA_TYPE_CATALOG = "catalog_overview";

    private final QdrantCourseCatalogReader catalogReader;
    private final AiApplicationFormResponder applicationFormResponder;
    private final OpenAiApiClient openAiApiClient;
    private final OpenAiChatResponseParser openAiChatResponseParser;
    private final ObjectMapper objectMapper;
    private final VectorStore vectorStore;
    private final DocumentIndexer documentIndexer;

    @Value("${catalog-overview.enabled:true}")
    private boolean enabled;

    @Value("${catalog-overview.courses-per-openai-batch:32}")
    private int coursesPerOpenAiBatch;

    @Async("backgroundExecutor")
    public void refreshCatalogOverviewDocuments() {
        if (!enabled) {
            log.info("ActionLog.CatalogOverviewContextService.refresh.SKIPPED disabled");
            return;
        }
        log.info("ActionLog.CatalogOverviewContextService.refresh.STARTED");
        try {
            List<QdrantCourseCatalogReader.CourseCatalogRow> rows = catalogReader.loadDistinctCoursesFromStore();
            if (rows.isEmpty()) {
                log.warn("ActionLog.CatalogOverviewContextService.refresh.NO_COURSES vector store boş və ya courseId-siz nöqtələr");
                vectorStore.delete(new FilterExpressionBuilder().eq("scope", "catalog").build());
                return;
            }
            List<Document> allNew = new ArrayList<>();
            List<List<QdrantCourseCatalogReader.CourseCatalogRow>> batches = partition(rows, coursesPerOpenAiBatch);
            int batchIndex = 0;
            for (List<QdrantCourseCatalogReader.CourseCatalogRow> batch : batches) {
                batchIndex++;
                String userJson = objectMapper.writeValueAsString(Map.of("courses", batch));
                String prompt = buildCatalogOverviewPrompt(batchIndex, batches.size());
                String fullUserMessage = prompt + "\n\nCatalog snapshot JSON (from vector store aggregation):\n" + userJson;

                Map<String, Object> mapResponse = new LinkedHashMap<>(
                        applicationFormResponder.buildOpenAiPayload(null, fullUserMessage));
                mapResponse.put("response_format", Map.of("type", "json_object"));
                String payload = objectMapper.writeValueAsString(mapResponse);
                log.info("ActionLog.CatalogOverviewContextService.refresh.OPENAI_BATCH batch={} of={} payloadChars={}",
                        batchIndex, batches.size(), payload.length());

                String response = openAiApiClient.postChatCompletions(payload);
                String assistantJson = openAiChatResponseParser.extractAssistantContent(response);
                List<Document> parsed = parseDocumentsFromAssistantJson(assistantJson);
                for (Document d : parsed) {
                    allNew.add(sanitizeCatalogDocument(d));
                }
            }
            if (allNew.isEmpty()) {
                log.warn("ActionLog.CatalogOverviewContextService.refresh.NO_DOCUMENTS_FROM_MODEL");
                return;
            }
            vectorStore.delete(new FilterExpressionBuilder().eq("scope", "catalog").build());
            documentIndexer.indexDocuments(allNew);
            log.info("ActionLog.CatalogOverviewContextService.refresh.SUCCESS docCount={}", allNew.size());
        } catch (Exception e) {
            log.error("ActionLog.CatalogOverviewContextService.refresh.FAILED", e);
        }
    }

    private static Document sanitizeCatalogDocument(Document doc) {
        Map<String, Object> meta = new HashMap<>();
        if (doc.getMetadata() != null) {
            for (Map.Entry<String, Object> e : doc.getMetadata().entrySet()) {
                if (e.getValue() != null) {
                    meta.put(e.getKey(), e.getValue());
                }
            }
        }
        meta.remove("courseId");
        meta.put("type", METADATA_TYPE_CATALOG);
        meta.put("scope", "catalog");
        meta.put("academy", "Ingress Academy");
        meta.put("language", "multilingual");
        return new Document(doc.getText(), meta);
    }

    private static <T> List<List<T>> partition(List<T> list, int size) {
        if (size <= 0) {
            throw new IllegalArgumentException("size must be positive");
        }
        List<List<T>> out = new ArrayList<>();
        for (int i = 0; i < list.size(); i += size) {
            out.add(list.subList(i, Math.min(i + size, list.size())));
        }
        return out;
    }

    private List<Document> parseDocumentsFromAssistantJson(String assistantJson) throws JsonProcessingException {
        if (assistantJson == null || assistantJson.isBlank()) {
            return List.of();
        }
        JsonNode root = objectMapper.readTree(assistantJson);
        JsonNode array = root.isObject() && root.has("documents") ? root.get("documents") : root;
        if (!array.isArray()) {
            throw new JsonProcessingException(
                    "Expected JSON object with \"documents\" array or a top-level array, got: " + root.getNodeType()) {
            };
        }
        return objectMapper.convertValue(array, new TypeReference<List<Document>>() {
        });
    }

    /**
     * {@link ContextCreatorService#buildContextIndexingPrompt} ilə eyni üslubda trilinqal sənədlər,
     * amma tək kursa bağlı retrieval üçün deyil — bütün kataloq və ümumi istifadəçi niyyətləri üçün.
     */
    private static String buildCatalogOverviewPrompt(int batchIndex, int batchTotal) {
        String batchHint = batchTotal > 1
                ? ("This is catalog batch " + batchIndex + " of " + batchTotal
                + " (disjoint subsets of courses). Still write academy-wide documents; do not focus on one course id only.)")
                : "The JSON lists all courses currently present in the vector store snapshot.";
        return """
                You are an AI that generates rich semantic search contexts for a vector database (Qdrant).
                Users will ask in Azerbaijani, English, or Russian. Every document's "content" MUST include all three languages.

                %s

                Input: JSON object with key "courses" — array of { "courseId", "courseName", "instructors", "excerpt" }.
                Values come from existing indexed vectors (aggregated). Use them as facts; do not invent courses or instructors not present in this JSON.

                Your task:
                Generate several documents that help when users ask GENERAL questions WITHOUT choosing a specific course yet, for example:
                - What courses / programs does the academy offer? Which one should I pick?
                - Compare directions, levels, or formats at a high level (no fabricated details beyond the JSON)
                - Mentors / teachers across the catalog (only names/roles appearing in "instructors" or "excerpt")
                - How to navigate the catalog, beginner guidance, career-oriented overviews tied to listed courses only

                CRITICAL metadata rules (unlike per-course indexing):
                - Do NOT put a single real course id into metadata as the primary scope. OMIT the "courseId" metadata key entirely from every document.
                - Set "type" to "catalog_overview" and "scope" to "catalog" in metadata (plus "academy": "Ingress Academy", "language": "multilingual").
                - You may mention multiple course names or ids inside the prose "content" when helpful for search, but documents must read as catalog-level context, not a single-course dossier.

                MANDATORY trilingual layout for normal context documents — use these exact labels on their own line, then a paragraph of natural prose (no bullet lists):
                Azərbaycan:
                <fluent Azerbaijani text for this perspective>
                English:
                <fluent English text — same meaning>
                Русский:
                <fluent Russian text — same meaning>

                MANDATORY trilingual layout for Q&A documents (metadata type "qa" in addition to catalog tags above):
                Azərbaycan:
                Sual: <natural question> Cavab: <clear answer>
                English:
                Question: <natural question> Answer: <clear answer>
                Русский:
                Вопрос: <natural question> Ответ: <clear answer>

                Aim for about 10–16 normal context documents and 8–14 Q&A documents for this batch (fewer if the batch has very few courses).
                Q&A must reflect real user intent for catalog-level queries in all three languages.

                Output shape (required — OpenAI JSON mode):
                Return a single JSON object with one property "documents" whose value is the array of all items.
                Example (structure only):
                {"documents":[ {...}, {...} ]}

                Each item has "content" (string) and "metadata" (object). Use \\n inside "content" for newlines.
                Metadata must include: "type" (either a short context label like "catalog_theme" or "qa"), "scope": "catalog", "academy": "Ingress Academy", "language": "multilingual".
                For Q&A items set "type": "qa". Never include "courseId" in metadata.

                Rules:
                - Do NOT hallucinate courses, prices, schedules, or mentors absent from the JSON
                - Each document must be semantically different
                - Do NOT wrap the response in markdown or code fences
                - Your entire reply must be one valid JSON object: start with { and end with }

                Return exactly: {"documents":[ ...all document objects... ]}
                """.formatted(batchHint);
    }
}
