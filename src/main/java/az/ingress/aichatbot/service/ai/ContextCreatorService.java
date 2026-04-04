package az.ingress.aichatbot.service.ai;

import az.ingress.aichatbot.client.CourseDetailedDTO;
import az.ingress.aichatbot.client.openai.OpenAiApiClient;
import az.ingress.aichatbot.client.openai.OpenAiChatResponseParser;
import az.ingress.aichatbot.service.chat.AiApplicationFormResponder;
import az.ingress.aichatbot.util.CourseJsonChunker;
import az.ingress.aichatbot.util.IndexedDocumentCourseId;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ContextCreatorService {

    private final DocumentIndexer documentIndexer;
    private final ObjectMapper objectMapper;
    private final AiApplicationFormResponder applicationFormResponder;
    private final OpenAiApiClient openAiApiClient;
    private final OpenAiChatResponseParser openAiChatResponseParser;

    @Value("${context-creator.max-course-json-chars:16000}")
    private int maxCourseJsonChars;

    @Async("backgroundExecutor")
    public void initDataInBatches(CourseDetailedDTO course) throws IOException, InterruptedException {
        String courseId = course != null ? course.getId() : null;
        log.info("ActionLog.ContextCreatorService.initDataInBatches.STARTED courseId={}", courseId);
        try {
            List<String> jsonChunks = CourseJsonChunker.toJsonChunks(course, objectMapper, maxCourseJsonChars);

            String monolithicJson = objectMapper.writeValueAsString(course);
            int monolithicJsonLength = monolithicJson != null ? monolithicJson.length() : 0;
            List<Integer> chunkLengths = new ArrayList<>(jsonChunks.size());
            int chunksJsonTotal = 0;
            int largestChunkJson = 0;
            for (String c : jsonChunks) {
                int len = c != null ? c.length() : 0;
                chunkLengths.add(len);
                chunksJsonTotal += len;
                largestChunkJson = Math.max(largestChunkJson, len);
            }
            long chunksOverLimit = chunkLengths.stream().filter(l -> l > maxCourseJsonChars).count();
            String chunkLengthsJoined = chunkLengths.stream().map(String::valueOf).collect(Collectors.joining(","));

            log.info(
                    "ActionLog.ContextCreatorService.initDataInBatches.CHUNK_VERIFICATION courseId={} courseName={} chunkCount={} maxCharsPerChunk={} monolithicJsonLength={} chunkJsonLengths=[{}] chunksJsonTotalChars={} largestChunkJsonChars={} chunksOverMaxChars={}",
                    courseId,
                    course != null ? course.getName() : null,
                    jsonChunks.size(),
                    maxCourseJsonChars,
                    monolithicJsonLength,
                    chunkLengthsJoined,
                    chunksJsonTotal,
                    largestChunkJson,
                    chunksOverLimit);
            if (chunksOverLimit > 0) {
                log.warn(
                        "ActionLog.ContextCreatorService.initDataInBatches.CHUNK_VERIFICATION_WARN courseId={} chunksOverMaxChars={} maxCharsPerChunk={} hint=review CourseJsonChunker or context-creator.max-course-json-chars",
                        courseId,
                        chunksOverLimit,
                        maxCourseJsonChars);
            }
            if (log.isDebugEnabled()) {
                for (int i = 0; i < chunkLengths.size(); i++) {
                    log.debug("ActionLog.ContextCreatorService.initDataInBatches.CHUNK_DETAIL courseId={} part={} of={} jsonLength={}",
                            courseId, i + 1, chunkLengths.size(), chunkLengths.get(i));
                }
            }

            String courseLocaleHint = course != null
                    ? MultilingualRetrievalHints.contentLangFromCourseId(course.getId())
                    : "en";
            String prompt = buildContextIndexingPrompt(courseLocaleHint);

            List<Document> mergedDocs = new ArrayList<>();
            for (int i = 0; i < jsonChunks.size(); i++) {
                String chunkJson = jsonChunks.get(i);
                String userContent = jsonChunks.size() == 1
                        ? chunkJson
                        : ("Course JSON part " + (i + 1) + " of " + jsonChunks.size()
                        + " (same course; use only this JSON; id field is the course id):\n" + chunkJson);

                Map<String, Object> mapResponse = new LinkedHashMap<>(
                        applicationFormResponder.buildOpenAiPayload(null, prompt + "\n" + userContent));
                mapResponse.put("response_format", Map.of("type", "json_object"));
                var payload = objectMapper.writeValueAsString(mapResponse);
                int chunkOnlyLength = chunkJson != null ? chunkJson.length() : 0;
                int requestPayloadLength = payload != null ? payload.length() : 0;
                log.info(
                        "ActionLog.ContextCreatorService.initDataInBatches.OPENAI_REQUEST_SENDING courseId={} part={} of={} chunkJsonLength={} requestPayloadLength={}",
                        courseId,
                        i + 1,
                        jsonChunks.size(),
                        chunkOnlyLength,
                        requestPayloadLength);
                String response = openAiApiClient.postChatCompletions(payload);
                String newResponse = openAiChatResponseParser.extractAssistantContent(response);
                System.out.println(newResponse);
                log.info("ActionLog.ContextCreatorService.initDataInBatches.OPENAI_CONTENT_EXTRACTED courseId={} part={} contentLength={}",
                        courseId, i + 1, newResponse != null ? newResponse.length() : 0);

                List<Document> newDocs = parseDocumentsFromAssistantJson(newResponse);
                if (newDocs != null && !newDocs.isEmpty()) {
                    mergedDocs.addAll(newDocs);
                }
            }

            log.info("ActionLog.ContextCreatorService.initDataInBatches.DOCUMENTS_PARSED courseId={} docCount={}",
                    courseId, mergedDocs.size());

            List<Document> withCourse = IndexedDocumentCourseId.withCourseId(mergedDocs, courseId);
            documentIndexer.indexDocuments(withCourse);
            log.info("ActionLog.ContextCreatorService.initDataInBatches.SUCCESS courseId={}", courseId);
        } catch (IOException | InterruptedException e) {
            log.error("ActionLog.ContextCreatorService.initDataInBatches.FAILED courseId={}", courseId, e);
            throw e;
        } catch (RuntimeException e) {
            log.error("ActionLog.ContextCreatorService.initDataInBatches.FAILED courseId={}", courseId, e);
            throw e;
        }
    }

    /**
     * Prefers {@code {"documents":[...]}} (used with OpenAI {@code response_format: json_object}). Falls back to a raw array.
     */
    private List<Document> parseDocumentsFromAssistantJson(String assistantJson) throws JsonProcessingException {
        if (assistantJson == null || assistantJson.isBlank()) {
            return List.of();
        }
        JsonNode root = objectMapper.readTree(assistantJson);
        JsonNode array = root.isObject() && root.has("documents") ? root.get("documents") : root;
        if (!array.isArray()) {
            throw new JsonProcessingException(
                    "Expected JSON object with \"documents\" array or a top-level array, got: " + root.getNodeType()) {};
        }
        return objectMapper.convertValue(array, new TypeReference<List<Document>>() {
        });
    }

    /**
     * Single consolidated prompt: trilingual documents, topics, counts (full vs partial), JSON shape.
     */
    private static String buildContextIndexingPrompt(String courseLocaleHint) {
        return """
                You build search documents for Qdrant from course JSON. Users query in Azerbaijani, English, or Russian.

                Course locale hint (from id): %s — keep source-language text accurate; translate to the other two languages without adding facts.

                User message may be (A) full course JSON or (B) one slice only, prefixed with "Course JSON part i of n". For (B): use ONLY that JSON; skip topics missing there; if instructors/duration are absent here, do not answer them until such a slice exists.

                Every array item has "content" (string) and "metadata" (object). Each content MUST contain ALL THREE sections (Azərbaycan, English, Русский). Missing any section is invalid:
                Azərbaycan:
                English:
                Русский:
                Normal context: fluent prose paragraphs under each label (no bullet lists), facts only from JSON.
                Q&A (metadata.type = qa): under each label use Sual/Cavab, Question/Answer, Вопрос/Ответ.

                Topics and synonyms (vary wording so search matches):
                - Overview: description, outcomes, audience, careers, tools, keywords (Include natural synonyms and alternative phrasings in Azerbaijani and Russian where applicable).
                - Simple Q&A when data exists: name, level, format, price.
                - HIGH-PRIORITY when JSON has durationInWeeks, sessionsPerWeek, hoursPerSession, and/or month: add Q&A plus at least one context doc with casual phrasing (e.g. neçə saat, həftədə/ayda neçə dəfə, neçə həftə/ay; English/Russian equivalents; schedule, rhythm, length). Never invent numbers.
                - HIGH-PRIORITY when JSON has instructors: Q&A + context using mentor, teacher, instructor, trainer, müəllim, muellim, təlimçi, məşqçi, преподаватель, наставник, тренер, etc. Answers only from that JSON.

                Write in a natural, human-like style. Avoid repetition across documents.
                Volume: Full course in one message — at least 15 context items and 15 qa items; several qa must be high-priority when fields exist. Partial slice — 12–18 items of each type (context and qa); tiny slice — at least 1 context + 1 qa if any facts exist.

                Hard rules: metadata.courseId = JSON "id" on every item; academy = Ingress Academy; language = multilingual; omit unknown metadata keys; never null; facts only; no markdown fences; inside JSON strings do not use raw unescaped double quotes (use single quotes in prose or omit).

                Output (json_object mode): exactly one object {"documents":[...]} . Each element example:
                {"content":"Azərbaycan:\\n...\\nEnglish:\\n...\\nРусский:\\n...","metadata":{"courseId":"<id>","academy":"Ingress Academy","language":"multilingual","type":"<label or qa>","category":"...","level":"..."}}
                Omit optional metadata keys if unknown. type is "qa" for question-answer items.
                """.formatted(courseLocaleHint);
    }
}
