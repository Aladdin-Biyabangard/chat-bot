package az.ingress.aichatbot.service.ai;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentRetrievalService {

    private final VectorStore retriever;

    public List<Document> findSimilarDocuments(String query) {
        log.info("ActionLog.DocumentRetrievalService.findSimilarDocuments.STARTED queryLength={}",
                query != null ? query.length() : 0);
        List<Document> docs = retriever.similaritySearch(query);
        log.info("ActionLog.DocumentRetrievalService.findSimilarDocuments.SUCCESS resultCount={}", docs.size());
        return docs;
    }

    public List<Document> findSimilarDocumentsWithFilters(String query, Map<String, Object> filter) {
        return findSimilarDocumentsWithFilters(query, filter, 4, 0.7);
    }

    /**
     * @param query    Must be natural language — this string is embedded for similarity search (never pass raw IDs).
     * @param topK     More chunks when the filter already scopes to one course (breadth).
     * @param similarityThreshold Lower slightly if recall is poor (e.g. AZ question vs EN indexed text).
     */
    public List<Document> findSimilarDocumentsWithFilters(String query, Map<String, Object> filter, int topK,
                                                          double similarityThreshold) {

        var requestBuilder = SearchRequest.builder()
                .query(query != null ? query : "")
                .topK(Math.max(1, topK))
                .similarityThreshold(similarityThreshold);

        if (filter != null && !filter.isEmpty()) {
            String filterExpr = mapToFilterExpression(filter);
            log.info("ActionLog.DocumentRetrievalService.findSimilarDocumentsWithFilters.FILTER filterExpr={}", filterExpr);
            requestBuilder.filterExpression(filterExpr);
        }

        var request = requestBuilder.build();
        List<Document> docs = retriever.similaritySearch(request);
        log.info("ActionLog.DocumentRetrievalService.findSimilarDocumentsWithFilters.SUCCESS resultCount={}", docs.size());
        return docs;
    }

    public String mapToFilterExpression(Map<String, Object> filter) {
        return filter.entrySet().stream()
                .map(e -> {
                    String key = e.getKey();
                    Object value = e.getValue();

                    if (value instanceof String strVal) {
                        strVal = strVal.replace("'", "\\'"); // tırnaqları escape et
                        return key + " == '" + strVal + "'";
                    } else if (value instanceof List<?> listVal) {
                        String joined = listVal.stream()
                                .map(Object::toString)
                                .map(s -> "'" + s.replace("'", "\\'") + "'")
                                .collect(Collectors.joining(", "));
                        return key + " in [" + joined + "]";
                    } else if (value instanceof Set<?> setVal) {
                        String joined = setVal.stream()
                                .map(Object::toString)
                                .map(s -> "'" + s.replace("'", "\\'") + "'")
                                .collect(Collectors.joining(", "));
                        return key + " in [" + joined + "]";
                    } else if (value != null) {
                        return key + " == " + value.toString();
                    } else {
                        return key + " == ''";
                    }
                })
                .collect(Collectors.joining(" AND "));
    }
}
