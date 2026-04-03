package az.ingress.aichatbot.client;


import lombok.Data;

import java.util.List;
import java.util.Set;

@Data
public class CourseDetailedDTO {

    private String id;

    private String name;

    private String mainLanguageVId;

    private Set<String> searchKeys;
    private String metaTitle;
    private String metaDescription;

    private String description;

    private String icon;

    private CourseLevel level;

    private CourseFormat courseFormat;

    private Set<String> tags;

    private Set<CategoryShortInfo> categories;

    private List<SyllabusResponse> syllabus;

    private Set<FAQDto> faq;

    private List<PersonProfileResponse> instructors;

    public List<CourseAdvantage> advantages;

    private double durationInWeeks;

    private double sessionsPerWeek;

    private double hoursPerSession;

    private double month;

    private Set<String> objectives;

    private Set<String> prerequisites;

    private Set<String> recordingUrls;

    private String syllabusUrl;

    private CourseResponse previousCourse;

    private CourseResponse nextCourse;

    private Set<CourseResponse> relatedCourses;

}