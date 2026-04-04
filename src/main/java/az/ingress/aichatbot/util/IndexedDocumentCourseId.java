package az.ingress.aichatbot.util;

import org.springframework.ai.document.Document;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Ensures every vector-store document carries {@code courseId} for filtered retrieval.
 */
public final class IndexedDocumentCourseId {

    private IndexedDocumentCourseId() {
    }

    public static Document withCourseId(Document doc, String courseId) {
        if (doc == null) {
            throw new IllegalArgumentException("document must not be null");
        }
        if (courseId == null || courseId.isBlank()) {
            throw new IllegalArgumentException("courseId must not be blank for indexed documents");
        }
        Map<String, Object> meta = new HashMap<>();
        if (doc.getMetadata() != null) {
            for (Map.Entry<String, Object> e : doc.getMetadata().entrySet()) {
                if (e.getValue() != null) {
                    meta.put(e.getKey(), e.getValue());
                }
            }
        }
        meta.put("courseId", courseId);
        return new Document(doc.getText(), meta);
    }

    public static List<Document> withCourseId(List<Document> docs, String courseId) {
        if (docs == null || docs.isEmpty()) {
            return docs == null ? List.of() : docs;
        }
        List<Document> out = new ArrayList<>(docs.size());
        for (Document d : docs) {
            out.add(withCourseId(d, courseId));
        }
        return out;
    }
}
