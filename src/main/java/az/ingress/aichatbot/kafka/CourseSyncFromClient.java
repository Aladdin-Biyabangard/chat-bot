package az.ingress.aichatbot.kafka;

import az.ingress.aichatbot.service.ai.CourseQdrantSyncService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Slf4j
@Component
@RequiredArgsConstructor
public class CourseSyncFromClient {

    private final CourseQdrantSyncService courseQdrantSyncService;

    //    @KafkaListener(
//            topics = "${spring.kafka.topic.course-sync}",
//            containerFactory = "courseSyncKafkaListenerContainerFactory")

    @Async("backgroundExecutor")
    public void onCourseSync(CourseSyncEvent event) throws IOException, InterruptedException {
        log.info("ActionLog.CourseSyncFromClient.onCourseSync.RECEIVED action={} courseId={}",
                event != null ? event.getAction() : null,
                event != null ? event.getCourseId() : null);
        try {
            courseQdrantSyncService.handle(event);
            log.info("ActionLog.CourseSyncFromClient.onCourseSync.SUCCESS action={} courseId={}",
                    event != null ? event.getAction() : null,
                    event != null ? event.getCourseId() : null);
        } catch (Exception e) {
            log.error("ActionLog.CourseSyncFromClient.onCourseSync.FAILED action={} courseId={} event={}",
                    event != null ? event.getAction() : null,
                    event != null ? event.getCourseId() : null,
                    event,
                    e);
            throw e;
        }
    }
}
