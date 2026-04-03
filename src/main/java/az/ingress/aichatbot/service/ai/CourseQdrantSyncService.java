package az.ingress.aichatbot.service.ai;

import az.ingress.aichatbot.client.CourseDetailedDTO;
import az.ingress.aichatbot.kafka.CourseSyncEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.stereotype.Service;

import java.io.IOException;

@Slf4j
@Service
@RequiredArgsConstructor
public class CourseQdrantSyncService {

    private final VectorStore vectorStore;
    private final CourseVectorMapper courseVectorMapper;
    private final ContextCreaterService contextCreaterService;

    public void handle(CourseSyncEvent event) throws IOException, InterruptedException {
        if (event == null || event.getCourseId() == null || event.getAction() == null) {
            log.warn("ActionLog.CourseQdrantSyncService.handle.SKIPPED invalid event={}", event);
            return;
        }
        log.info("ActionLog.CourseQdrantSyncService.handle.STARTED action={} courseId={}", event.getAction(), event.getCourseId());

        boolean completed = switch (event.getAction()) {
            case DELETE -> {
                deleteByCourseId(event.getCourseId());
                yield true;
            }
            case CREATE, UPDATE -> upsertCourse(event.getCourse());
            default -> {
                log.warn("ActionLog.CourseQdrantSyncService.handle.UNKNOWN_ACTION action={} courseId={}",
                        event.getAction(), event.getCourseId());
                yield false;
            }
        };
        if (completed) {
            log.info("ActionLog.CourseQdrantSyncService.handle.SUCCESS action={} courseId={}", event.getAction(), event.getCourseId());
        }
    }

    private void deleteByCourseId(String courseId) {
        log.info("ActionLog.CourseQdrantSyncService.deleteByCourseId.STARTED courseId={}", courseId);
        vectorStore.delete(new FilterExpressionBuilder().eq("courseId", courseId).build());
        log.info("ActionLog.CourseQdrantSyncService.deleteByCourseId.SUCCESS courseId={}", courseId);
    }

    /**
     * Removes existing points for this {@code courseId} (if any), then re-indexes.
     * Covers both new courses and updates.
     */
    private boolean upsertCourse(CourseDetailedDTO course) throws IOException, InterruptedException {
        if (course == null || course.getId() == null) {
            log.warn("ActionLog.CourseQdrantSyncService.upsertCourse.SKIPPED missing course payload");
            return false;
        }
        String id = course.getId();
        log.info("ActionLog.CourseQdrantSyncService.upsertCourse.STARTED courseId={}", id);
        deleteByCourseId(id);
        System.out.println(course);
        var docs = courseVectorMapper.mapToDocuments(course);
        System.out.println(docs);
        log.info("ActionLog.CourseQdrantSyncService.upsertCourse.MAPPED_DOCUMENTS courseId={} documentCount={}", id, docs.size());
        vectorStore.add(docs);
        log.info("ActionLog.CourseQdrantSyncService.upsertCourse.VECTOR_STORE_ADD_SUCCESS courseId={}", id);
        contextCreaterService.initDataInBatches(course);
        log.info("ActionLog.CourseQdrantSyncService.upsertCourse.AI_BATCH_INIT_DISPATCHED courseId={}", id);
        log.info("ActionLog.CourseQdrantSyncService.upsertCourse.SUCCESS courseId={}", id);
        return true;
    }
}
