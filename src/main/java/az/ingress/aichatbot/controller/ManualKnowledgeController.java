package az.ingress.aichatbot.controller;

import az.ingress.aichatbot.model.ManualKnowledgeIngestRequest;
import az.ingress.aichatbot.model.ManualKnowledgeIngestResponse;
import az.ingress.aichatbot.service.ai.ManualKnowledgeIngestService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@CrossOrigin(originPatterns = {
        "http://localhost:*",
        "http://127.0.0.1:*",
        "https://ingress.academy",
        "https://*.ingress.academy"
})
@RequestMapping("api/v1/chat")
@RequiredArgsConstructor
public class ManualKnowledgeController {

    private final ManualKnowledgeIngestService manualKnowledgeIngestService;

    /**
     * Qdrant-a əl ilə məzmun əlavə: ümumi mətn və ya sual+cavab; istəyə görü kurs id.
     * Yalnız ADMIN və DIRECTOR (JWT).
     */
    @PostMapping("/manual-knowledge")
    public ManualKnowledgeIngestResponse ingest(@RequestBody ManualKnowledgeIngestRequest request) {
        int n = manualKnowledgeIngestService.ingest(request);
        return new ManualKnowledgeIngestResponse(n);
    }
}
