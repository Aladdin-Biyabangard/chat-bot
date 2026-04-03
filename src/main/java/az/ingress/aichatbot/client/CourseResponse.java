package az.ingress.aichatbot.client;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Set;

@AllArgsConstructor
@NoArgsConstructor
@Builder
@Data
public class CourseResponse {

    private String id;

    private String name;

    private String mainLanguageVId;

    private Set<String> searchKeys;
    private String metaTitle;
    private String metaDescription;

    private String type;

    private CourseFormat courseFormat;

    private String description;

    private String icon;

    private CourseLevel level;

    private Set<String> tags;

    private Set<CategoryShortInfo> categories;

    private Set<String> instructors;

    private double durationInWeeks;

    private double sessionsPerWeek;

    private double hoursPerSession;

    private double month;

    private String syllabusUrl;

}
