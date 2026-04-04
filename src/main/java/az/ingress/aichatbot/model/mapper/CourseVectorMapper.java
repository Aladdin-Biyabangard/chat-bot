package az.ingress.aichatbot.model.mapper;

import az.ingress.aichatbot.client.CourseDetailedDTO;
import az.ingress.aichatbot.service.ai.MultilingualRetrievalHints;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class CourseVectorMapper {

    public List<Document> mapToDocuments(CourseDetailedDTO course) {

        List<Document> docs = new ArrayList<>();
        Map<String, Object> baseMetadata = buildMetadata(course);

        // =========================
        // 1️⃣ CORE DOCUMENT (rich + instructors included)
        // =========================
        docs.add(new Document(
                buildCoreContent(course),
                enrichMetadata(baseMetadata, "core")
        ));

        // =========================
        // 2️⃣ FAQ / Q&A Documents
        // =========================
        if (course.getFaq() != null) {
            course.getFaq().forEach(faq ->
                    docs.add(new Document(
                            "Question: " + safe(faq.getQuestion()) +
                                    " Answer: " + safe(faq.getAnswer()),
                            enrichMetadata(baseMetadata, "qa")
                    ))
            );
        }

        // =========================
        // 3️⃣ Modules / Topics (optional micro-documents)
        // =========================
        if (course.getSyllabus() != null) {
            course.getSyllabus().forEach(module -> {
                docs.add(new Document(
                        "Module: " + safe(module.getName()) +
                                " covering topics: " +
                                (module.getChildren() != null
                                        ? module.getChildren().stream()
                                        .map(c -> safe(c.getName()))
                                        .collect(Collectors.joining(", "))
                                        : ""),
                        enrichMetadata(baseMetadata, "module")
                ));
            });
        }

        // =========================
        // 4️⃣ Relations
        // =========================
        addCourseRelations(course, docs, baseMetadata);

        return docs;
    }

    // =====================================================
    // 🔥 CORE CONTENT (ALL-IN-ONE RICH DOCUMENT, instructors included)
    // =====================================================
    private String buildCoreContent(CourseDetailedDTO course) {
        String objectives = course.getObjectives() != null
                ? String.join("; ", course.getObjectives())
                : "";
        String prerequisites = course.getPrerequisites() != null
                ? String.join("; ", course.getPrerequisites())
                : "";
        String advantages = course.getAdvantages() != null
                ? course.getAdvantages().stream()
                .map(a -> safe(a.getTitle()) + ": " + safe(a.getDescription()))
                .collect(Collectors.joining("; "))
                : "";
        String syllabusSummary = course.getSyllabus() != null
                ? course.getSyllabus().stream()
                .map(m -> safe(m.getName()) +
                        (m.getChildren() != null
                                ? " [" + m.getChildren().stream()
                                .map(c -> safe(c.getName()))
                                .collect(Collectors.joining(", ")) + "]"
                                : "")
                )
                .collect(Collectors.joining("; "))
                : "";
        String instructors = course.getInstructors() != null
                ? course.getInstructors().stream()
                .map(inst -> {
                    String companyInfo = inst.getWorkPlace() != null
                            ? ", works at " + safe(inst.getWorkPlace().getName()) +
                            " [" + String.join(", ", toList(Collections.singleton(inst.getWorkPlace().getName())) + "]")
                            : "";
                    return safe(inst.getName()) +
                            " (" + safe(inst.getPosition()) + ") - " +
                            safe(inst.getDescription()) +
                            companyInfo;
                })
                .collect(Collectors.joining("; "))
                : "";

        return """
        Course Title: %s.
        Description: %s.
        
        Level: %s
        Format: %s
        
        Duration:
        - Weeks: %.1f
        - Sessions per week: %.1f
        - Hours per session: %.1f
        - Total months: %.1f
        
        Objectives: %s.
        Prerequisites: %s.
        Advantages: %s.
        
        Syllabus Summary: %s.
        
        Skills & Tools: %s.
        Instructors: %s.
        """.formatted(
                safe(course.getName()),
                safe(course.getDescription()),

                safe(String.valueOf(course.getLevel())),
                safe(String.valueOf(course.getCourseFormat())),

                course.getDurationInWeeks(),
                course.getSessionsPerWeek(),
                course.getHoursPerSession(),
                course.getMonth(),

                objectives,
                prerequisites,
                advantages,

                syllabusSummary,

                safe(String.join(", ", toList(course.getTags()))),
                instructors
        );
    }

    // =====================================================
    // Relations handler
    // =====================================================
    private void addCourseRelations(CourseDetailedDTO course,
                                    List<Document> docs,
                                    Map<String, Object> baseMetadata) {

        if (course.getPreviousCourse() != null) {
            docs.add(new Document(
                    "Before taking this course, consider: " + safe(course.getPreviousCourse().getName()),
                    enrichMetadata(baseMetadata, "previous")
            ));
        }

        if (course.getNextCourse() != null) {
            docs.add(new Document(
                    "After this course, recommended next step: " + safe(course.getNextCourse().getName()),
                    enrichMetadata(baseMetadata, "next")
            ));
        }

        if (course.getRelatedCourses() != null) {
            course.getRelatedCourses().forEach(rel ->
                    docs.add(new Document(
                            "Related course: " + safe(rel.getName()),
                            enrichMetadata(baseMetadata, "related")
                    ))
            );
        }
    }

    // =====================================================
    // Metadata builder
    // =====================================================
    private Map<String, Object> buildMetadata(CourseDetailedDTO course) {
        Map<String, Object> meta = new HashMap<>();
        meta.put("courseId", safe(course.getId()));
        meta.put("courseName", safe(course.getName()));
        meta.put("level", safe(String.valueOf(course.getLevel())));
        meta.put("format", safe(String.valueOf(course.getCourseFormat())));
        meta.put("category", extractCategories(course));
        meta.put("tags", toList(course.getTags()));
        meta.put("objectives", toList(course.getObjectives()));
        meta.put("prerequisites", toList(course.getPrerequisites()));

        if (course.getPreviousCourse() != null && course.getPreviousCourse().getId() != null)
            meta.put("previousCourseId", course.getPreviousCourse().getId());
        if (course.getNextCourse() != null && course.getNextCourse().getId() != null)
            meta.put("nextCourseId", course.getNextCourse().getId());
        if (course.getRelatedCourses() != null && !course.getRelatedCourses().isEmpty()) {
            List<String> ids = course.getRelatedCourses().stream()
                    .map(c -> c != null ? c.getId() : null)
                    .filter(Objects::nonNull)
                    .toList();
            if (!ids.isEmpty()) meta.put("relatedCourseIds", ids);
        }

        meta.put("hasNext", course.getNextCourse() != null);
        meta.put("hasPrevious", course.getPreviousCourse() != null);

        return meta;
    }

    private Map<String, Object> enrichMetadata(Map<String, Object> base, String type) {
        Map<String, Object> enriched = new HashMap<>(base);
        enriched.put("type", type);
        return enriched;
    }

    private List<String> toList(Set<String> set) {
        return set != null ? new ArrayList<>(set) : List.of();
    }

    private String extractCategories(CourseDetailedDTO course) {
        if (course.getCategories() == null) return "";
        return course.getCategories().stream()
                .map(c -> safe(c.getCategoryName()))
                .collect(Collectors.joining(", "));
    }

    private String safe(String s) {
        return s != null ? s : "";
    }
}