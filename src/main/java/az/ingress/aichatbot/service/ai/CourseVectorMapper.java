package az.ingress.aichatbot.service.ai;

import az.ingress.aichatbot.client.CourseDetailedDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CourseVectorMapper {

    public List<Document> mapToDocuments(CourseDetailedDTO course) {

        List<Document> docs = new ArrayList<>();

        Map<String, Object> baseMetadata = buildMetadata(course);

        // =========================
        // 1️⃣ CORE DOCUMENT
        // =========================
        docs.add(new Document(
                buildCoreContent(course),
                enrichMetadata(baseMetadata, "core")
        ));

        // =========================
        // 2️⃣ OBJECTIVES
        // =========================
        if (course.getObjectives() != null) {
            course.getObjectives().forEach(obj ->
                    docs.add(new Document(
                            "This course objective focuses on: " + safe(obj),
                            enrichMetadata(baseMetadata, "objective")
                    ))
            );
        }

        // =========================
        // 3️⃣ PREREQUISITES
        // =========================
        if (course.getPrerequisites() != null) {
            course.getPrerequisites().forEach(pre ->
                    docs.add(new Document(
                            "Before taking this course, you should know: " + safe(pre),
                            enrichMetadata(baseMetadata, "prerequisite")
                    ))
            );
        }

        // =========================
        // 4️⃣ ADVANTAGES
        // =========================
        if (course.getAdvantages() != null) {
            course.getAdvantages().forEach(adv ->
                    docs.add(new Document(
                            "One advantage of this course is: " +
                                    safe(adv.getTitle()) + ". " +
                                    safe(adv.getDescription()),
                            enrichMetadata(baseMetadata, "advantage")
                    ))
            );
        }

        // =========================
        // 5️⃣ FAQ (VERY POWERFUL FOR RAG)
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
        // 6️⃣ INSTRUCTORS
        // =========================
        if (course.getInstructors() != null) {
            course.getInstructors().forEach(inst -> {

                // Instructor info
                docs.add(new Document(
                        "This course is taught by " + safe(inst.getName()) +
                                ", who works as " + safe(inst.getPosition()) +
                                ". " + safe(inst.getDescription()),
                        enrichMetadata(baseMetadata, "instructor")
                ));

                // Company info (🔥 əlavə etdik)
                if (inst.getWorkPlace() != null) {
                    docs.add(new Document(
                            safe(inst.getName()) + " works at " +
                                    safe(inst.getWorkPlace().getName()) +
                                    ", which is relevant to this course domain.",
                            enrichMetadata(baseMetadata, "company")
                    ));

                    // Company keywords (search boost üçün)
                    if (inst.getWorkPlace().getTags() != null) {
                        docs.add(new Document(
                                "Company " + safe(inst.getWorkPlace().getName()) +
                                        " is associated with: " +
                                        String.join(", ", inst.getWorkPlace().getTags()),
                                enrichMetadata(baseMetadata, "company_keywords")
                        ));
                    }
                }
            });
        }

        // =========================
        // 7️⃣ RELATIONS (🔥 CRITICAL)
        // =========================
        addCourseRelations(course, docs, baseMetadata);

        return docs;
    }

    // =====================================================
    // 🔥 CORE CONTENT (RICH + KEYWORD HEAVY)
    // =====================================================
    private String buildCoreContent(CourseDetailedDTO course) {
        return """
                Course Title: %s.
                Description: %s.
                This course is categorized under %s and is suitable for %s level learners.
                It is delivered in %s format and runs for approximately %.1f weeks.
                This course helps students gain practical and theoretical knowledge in this domain.
                """.formatted(
                safe(course.getName()),
                safe(course.getDescription()),
                extractCategories(course),
                safe(String.valueOf(course.getLevel())),
                safe(String.valueOf(course.getCourseFormat())),
                course.getDurationInWeeks()
        );
    }

    // =====================================================
    // 🔥 RELATION HANDLER
    // =====================================================
    private void addCourseRelations(CourseDetailedDTO course,
                                    List<Document> docs,
                                    Map<String, Object> baseMetadata) {

        if (course.getPreviousCourse() != null) {
            docs.add(new Document(
                    "Before taking this course, you may consider " +
                            safe(course.getPreviousCourse().getName()) +
                            " as a foundational step.",
                    enrichMetadata(baseMetadata, "previous")
            ));
        }

        if (course.getNextCourse() != null) {
            docs.add(new Document(
                    "After completing this course, the next recommended step is " +
                            safe(course.getNextCourse().getName()) +
                            " to continue your learning journey.",
                    enrichMetadata(baseMetadata, "next")
            ));
        }

        if (course.getRelatedCourses() != null) {
            course.getRelatedCourses().forEach(rel ->
                    docs.add(new Document(
                            "A related course you might also be interested in is " +
                                    safe(rel.getName()) +
                                    ", which covers similar or complementary topics.",
                            enrichMetadata(baseMetadata, "related")
                    ))
            );
        }
    }

    // =====================================================
    // 🔥 METADATA BUILDER (FILTER READY)
    // =====================================================
    private Map<String, Object> buildMetadata(CourseDetailedDTO course) {

        Map<String, Object> meta = new HashMap<>();

        meta.put("courseId", safe(course.getId()));
        meta.put("contentLang", MultilingualRetrievalHints.contentLangFromCourseId(course.getId()));
        meta.put("courseName", safe(course.getName()));
        meta.put("level", safe(String.valueOf(course.getLevel())));
        meta.put("format", safe(String.valueOf(course.getCourseFormat())));
        meta.put("category", extractCategories(course));

        meta.put("tags", toList(course.getTags()));
        meta.put("objectives", toList(course.getObjectives()));
        meta.put("prerequisites", toList(course.getPrerequisites()));

        // 🔥 relations (filter üçün) — Spring AI metadata values must not be null
        if (course.getPreviousCourse() != null && course.getPreviousCourse().getId() != null) {
            meta.put("previousCourseId", course.getPreviousCourse().getId());
        }
        if (course.getNextCourse() != null && course.getNextCourse().getId() != null) {
            meta.put("nextCourseId", course.getNextCourse().getId());
        }
        if (course.getRelatedCourses() != null && !course.getRelatedCourses().isEmpty()) {
            List<String> ids = course.getRelatedCourses().stream()
                    .map(c -> c != null ? c.getId() : null)
                    .filter(Objects::nonNull)
                    .toList();
            if (!ids.isEmpty()) {
                meta.put("relatedCourseIds", ids);
            }
        }

        meta.put("hasNext", course.getNextCourse() != null);
        meta.put("hasPrevious", course.getPreviousCourse() != null);

        return meta;
    }

    // =====================================================
    // 🔥 METADATA ENRICHER (TYPE əlavə edir)
    // =====================================================
    private Map<String, Object> enrichMetadata(Map<String, Object> base, String type) {
        Map<String, Object> enriched = new HashMap<>(base);
        enriched.put("type", type);
        return enriched;
    }

    // =====================================================
    // UTILS
    // =====================================================
    private List<String> toList(Set<String> set) {
        return set != null ? new ArrayList<>(set) : List.of();
    }

    private String extractCategories(CourseDetailedDTO course) {
        if (course.getCategories() == null) return "";
        return course.getCategories()
                .stream()
                .map(c -> safe(c.getCategoryName()))
                .collect(Collectors.joining(", "));
    }

    private String safe(String s) {
        return s != null ? s : "";
    }
}