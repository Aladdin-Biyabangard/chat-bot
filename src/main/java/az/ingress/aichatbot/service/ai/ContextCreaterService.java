package az.ingress.aichatbot.service.ai;

import az.ingress.aichatbot.client.CourseDetailedDTO;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class ContextCreaterService {


    private final DocumentIndexer documentIndexer;
    private final ObjectMapper objectMapper;
    private final AiApplicationFormResponser aiClient;

    @Async("backgroundExecutor")
    public void initDataInBatches(CourseDetailedDTO course) throws IOException, InterruptedException {
        String courseId = course != null ? course.getId() : null;
        log.info("ActionLog.ContextCreaterService.initDataInBatches.STARTED courseId={}", courseId);
        try {
        // Batch-i JSON-a çeviririk
        String batchJson = objectMapper.writeValueAsString(course);
        log.info("ActionLog.ContextCreaterService.initDataInBatches.COURSE_JSON_READY courseId={} jsonLength={}",
                courseId, batchJson != null ? batchJson.length() : 0);

        String prompt = """
                You are an AI that generates rich semantic search contexts for a vector database (Qdrant).
                
                I will send you courses in JSON format.
                
                Your task:
                For EACH course, generate multiple different types of context documents that cover ALL possible ways a user might search or ask about this course.
                
                Each document must represent a different perspective.
                
                Create documents for:
                - Full detailed description
                - Short summary
                - Skills and technologies covered
                - Learning outcomes
                - Target audience (who is this for)
                - Use cases (real-world applications)
                - Career paths and job roles
                - Tools and frameworks mentioned
                - Keywords and search terms (important!)
                - Alternative phrasings and synonyms of the course topic
                
                Additionally:
                Generate realistic user questions and answers about the course.
                
                For Q&A:
                - Create at least 15 different question-answer pairs per course
                - Each Q&A must be saved as a SEPARATE document
                - Questions must reflect real user intent (beginner, career, tech, salary, difficulty, etc.)
                - Answers must be clear, helpful, and based ONLY on the given course data
                
                Format:
                
                For normal context:
                {
                  "content": "<rich natural text covering ONE specific perspective of the course>",
                  "metadata": {
                    "academy": "Ingress Academy",
                    "category": "<category>",
                    "level": "<level>",
                    "language": "<language>",
                    "type": "<context_type>"
                  }
                }
                
                For Q&A documents:
                {
                  "content": "Question: <user question> Answer: <clear answer>",
                  "metadata": {
                    "academy": "Ingress Academy",
                    "category": "<category>",
                    "level": "<level>",
                    "language": "<language>",
                    "type": "qa"
                  }
                }
                
                Rules:
                - Generate at least 15 normal context documents per course
                - Generate at least 15 Q&A documents per course
                - Each document must be semantically different
                - Use natural language, not bullet points
                - Include important keywords naturally
                - Do NOT hallucinate, use only given course data
                - VERY IMPORTANT: Do NOT wrap output in ```json or markdown
                - Return ONLY a valid JSON array
                - Output must be directly parsable JSON
                
                Return a flat JSON array of all documents.
                """;

        var mapResponse = aiClient.buildOpenAiPayload(null, prompt + "\n" + batchJson);
        var payload = objectMapper.writeValueAsString(mapResponse);
        log.info("ActionLog.ContextCreaterService.initDataInBatches.OPENAI_REQUEST_SENDING courseId={}", courseId);
        String response = aiClient.sendRequest(payload);

        String newResponse = extractContent(response);
        log.info("ActionLog.ContextCreaterService.initDataInBatches.OPENAI_CONTENT_EXTRACTED courseId={} contentLength={}",
                courseId, newResponse != null ? newResponse.length() : 0);

        List<Document> newDocs = objectMapper.readValue(newResponse, new TypeReference<List<Document>>() {
        });
        log.info("ActionLog.ContextCreaterService.initDataInBatches.DOCUMENTS_PARSED courseId={} docCount={}",
                courseId, newDocs != null ? newDocs.size() : 0);

        // Hər batch üçün Qdrant-a əlavə et
        documentIndexer.indexDocuments(newDocs);
        log.info("ActionLog.ContextCreaterService.initDataInBatches.SUCCESS courseId={}", courseId);
        } catch (IOException | InterruptedException e) {
            log.error("ActionLog.ContextCreaterService.initDataInBatches.FAILED courseId={}", courseId, e);
            throw e;
        } catch (RuntimeException e) {
            log.error("ActionLog.ContextCreaterService.initDataInBatches.FAILED courseId={}", courseId, e);
            throw e;
        }
    }

    private String extractContent(String responseBody) throws JsonProcessingException {
        Map<String, Object> json =
                  objectMapper.readValue(responseBody, Map.class);

        if (!json.containsKey("choices")) {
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
}
