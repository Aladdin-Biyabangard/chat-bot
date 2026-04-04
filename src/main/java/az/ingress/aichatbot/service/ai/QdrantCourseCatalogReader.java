package az.ingress.aichatbot.service.ai;

import az.ingress.aichatbot.util.QdrantPayloadValueConverter;
import io.qdrant.client.QdrantClient;
import io.qdrant.client.WithPayloadSelectorFactory;
import io.qdrant.client.grpc.JsonWithInt;
import io.qdrant.client.grpc.Points;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;

/**
 * Qdrant kolleksiyasını oxuyur və hər {@code courseId} üçün kurs adı + müəllim/xülasə xətti çıxarır.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QdrantCourseCatalogReader {

    public static final String PAYLOAD_DOC_CONTENT = "doc_content";

    private final QdrantClient qdrantClient;

    @Value("${qdrant.collection.name:my_store}")
    private String collectionName;

    @Value("${catalog-overview.scroll-page-size:256}")
    private int scrollPageSize;

    public List<CourseCatalogRow> loadDistinctCoursesFromStore() throws ExecutionException, InterruptedException {
        List<Points.RetrievedPoint> points = scrollAllPoints();
        Map<String, MutableAggregate> byCourse = new LinkedHashMap<>();
        for (Points.RetrievedPoint p : points) {
            aggregatePoint(byCourse, p.getPayloadMap());
        }
        List<CourseCatalogRow> rows = new ArrayList<>();
        for (MutableAggregate agg : byCourse.values()) {
            rows.add(agg.toRow());
        }
        rows.sort(Comparator.comparing(CourseCatalogRow::courseName, String.CASE_INSENSITIVE_ORDER));
        log.info("ActionLog.QdrantCourseCatalogReader.loadDistinctCoursesFromStore.SUCCESS distinctCourses={}", rows.size());
        return rows;
    }

    private void aggregatePoint(Map<String, MutableAggregate> byCourse, Map<String, JsonWithInt.Value> rawPayload) {
        Map<String, Object> m = QdrantPayloadValueConverter.toObjectMap(rawPayload);
        String type = str(m.get("type"));
        if ("catalog_overview".equals(type) || "user_message".equals(type)) {
            return;
        }
        String courseId = str(m.get("courseId"));
        if (courseId.isBlank()) {
            return;
        }
        String docContent = str(m.get(PAYLOAD_DOC_CONTENT));
        MutableAggregate agg = byCourse.computeIfAbsent(courseId, MutableAggregate::new);
        String courseNameMeta = str(m.get("courseName"));
        if (!courseNameMeta.isBlank()) {
            agg.courseName = courseNameMeta;
        }
        if ("core".equals(type)) {
            agg.coreContent = docContent;
            String inst = extractInstructorsLine(docContent);
            if (!inst.isBlank()) {
                agg.instructors = inst;
            }
        } else if (agg.coreContent == null && docContent.length() > agg.fallbackExcerpt.length()) {
            int cap = Math.min(480, docContent.length());
            agg.fallbackExcerpt = docContent.substring(0, cap);
        }
    }

    private List<Points.RetrievedPoint> scrollAllPoints() throws ExecutionException, InterruptedException {
        List<Points.RetrievedPoint> all = new ArrayList<>();
        Points.PointId offset = null;
        while (true) {
            Points.ScrollPoints.Builder b = Points.ScrollPoints.newBuilder()
                    .setCollectionName(collectionName)
                    .setLimit(Math.max(1, scrollPageSize))
                    .setWithPayload(WithPayloadSelectorFactory.enable(true));
            if (offset != null) {
                b.setOffset(offset);
            }
            Points.ScrollResponse response = qdrantClient.scrollAsync(b.build()).get();
            List<Points.RetrievedPoint> batch = response.getResultList();
            if (batch.isEmpty()) {
                break;
            }
            all.addAll(batch);
            Points.PointId next = response.getNextPageOffset();
            if (next == null || next.equals(Points.PointId.getDefaultInstance())) {
                break;
            }
            offset = next;
        }
        log.info("ActionLog.QdrantCourseCatalogReader.scrollAllPoints.SUCCESS pointCount={}", all.size());
        return all;
    }

    private static String extractInstructorsLine(String docContent) {
        if (docContent == null || docContent.isBlank()) {
            return "";
        }
        int idx = docContent.indexOf("Instructors:");
        if (idx < 0) {
            return "";
        }
        String tail = docContent.substring(idx + "Instructors:".length()).trim();
        int nl = tail.indexOf('\n');
        return nl > 0 ? tail.substring(0, nl).trim() : tail;
    }

    private static String str(Object o) {
        return o == null ? "" : o.toString().trim();
    }

    public record CourseCatalogRow(String courseId, String courseName, String instructors, String excerpt) {
    }

    private static final class MutableAggregate {
        final String courseId;
        String courseName = "";
        String instructors = "";
        String coreContent;
        String fallbackExcerpt = "";

        MutableAggregate(String courseId) {
            this.courseId = courseId;
        }

        CourseCatalogRow toRow() {
            String name = !courseName.isBlank() ? courseName : courseId;
            String excerpt;
            if (coreContent != null && !coreContent.isBlank()) {
                excerpt = coreContent.length() > 600 ? coreContent.substring(0, 600) + "…" : coreContent;
            } else {
                excerpt = fallbackExcerpt;
            }
            return new CourseCatalogRow(courseId, name, instructors, excerpt);
        }
    }
}
