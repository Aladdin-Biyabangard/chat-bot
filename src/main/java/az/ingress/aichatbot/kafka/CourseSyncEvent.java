package az.ingress.aichatbot.kafka;

import az.ingress.aichatbot.client.CourseDetailedDTO;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class CourseSyncEvent {

    private CourseSyncAction action;
    private String courseId;
    private CourseDetailedDTO course;
}
