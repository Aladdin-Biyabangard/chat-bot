package az.ingress.aichatbot.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;

@FeignClient(name = "course-service", url = "${course.service.url:http://localhost:9091/course-ms/v1/courses}")
public interface CourseClient {

    @GetMapping("/data")
    List<CourseDetailedDTO> getCourses();
}