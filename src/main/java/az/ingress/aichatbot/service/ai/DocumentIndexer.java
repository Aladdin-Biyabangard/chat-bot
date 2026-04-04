package az.ingress.aichatbot.service.ai;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentIndexer {
    private final VectorStore vectorStore;

    public void indexDocuments(List<Document> documents) {
        int n = documents != null ? documents.size() : 0;
        log.info("ActionLog.DocumentIndexer.indexDocuments.STARTED count={}", n);
        vectorStore.add(documents);
        log.info("ActionLog.DocumentIndexer.indexDocuments.SUCCESS count={}", n);
    }

}