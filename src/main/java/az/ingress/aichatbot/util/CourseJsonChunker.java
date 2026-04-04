package az.ingress.aichatbot.util;

import az.ingress.aichatbot.client.CourseDetailedDTO;
import az.ingress.aichatbot.client.SyllabusResponse;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Splits {@link CourseDetailedDTO} into several JSON payloads under a character limit
 * so each slice can be sent to the model without oversized inputs.
 */
@Slf4j
public final class CourseJsonChunker {

    private CourseJsonChunker() {
    }

    public static List<String> toJsonChunks(CourseDetailedDTO course, ObjectMapper objectMapper, int maxChars)
            throws JsonProcessingException {
        if (maxChars < 512) {
            throw new IllegalArgumentException("maxChars must be at least 512");
        }
        if (course == null) {
            return List.of(objectMapper.writeValueAsString(null));
        }
        List<String> chunks = new ArrayList<>();
        addCoreChunk(chunks, course, objectMapper, maxChars);
        addCollectionChunk(chunks, course, objectMapper, maxChars, "objectives", course.getObjectives());
        addCollectionChunk(chunks, course, objectMapper, maxChars, "prerequisites", course.getPrerequisites());
        addCollectionChunk(chunks, course, objectMapper, maxChars, "recordingUrls", course.getRecordingUrls());
        addDescriptionChunk(chunks, course, objectMapper, maxChars);
        addSyllabusChunks(chunks, course, objectMapper, maxChars);
        addCollectionChunk(chunks, course, objectMapper, maxChars, "faq", course.getFaq());
        addCollectionChunk(chunks, course, objectMapper, maxChars, "instructors", course.getInstructors());
        addCollectionChunk(chunks, course, objectMapper, maxChars, "advantages", course.getAdvantages());
        addRelationsChunk(chunks, course, objectMapper, maxChars);
        if (chunks.isEmpty()) {
            chunks.add(objectMapper.writeValueAsString(baseIdentity(course)));
        }
        return chunks;
    }

    private static Map<String, Object> baseIdentity(CourseDetailedDTO course) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", course.getId());
        m.put("name", course.getName());
        return m;
    }

    private static void addCoreChunk(List<String> chunks, CourseDetailedDTO course, ObjectMapper om, int maxChars)
            throws JsonProcessingException {
        Map<String, Object> m = baseIdentity(course);
        putIfPresent(m, "mainLanguageVId", course.getMainLanguageVId());
        putIfPresent(m, "searchKeys", course.getSearchKeys());
        putIfPresent(m, "metaTitle", course.getMetaTitle());
        putIfPresent(m, "metaDescription", course.getMetaDescription());
        putIfPresent(m, "level", course.getLevel());
        putIfPresent(m, "courseFormat", course.getCourseFormat());
        putIfPresent(m, "tags", course.getTags());
        putIfPresent(m, "categories", course.getCategories());
        putIfPresent(m, "durationInWeeks", course.getDurationInWeeks());
        putIfPresent(m, "sessionsPerWeek", course.getSessionsPerWeek());
        putIfPresent(m, "hoursPerSession", course.getHoursPerSession());
        putIfPresent(m, "month", course.getMonth());
        putIfPresent(m, "icon", course.getIcon());
        putIfPresent(m, "syllabusUrl", course.getSyllabusUrl());
        tryEmitOrSliceMeta(chunks, course, m, om, maxChars);
    }

    private static void addDescriptionChunk(List<String> chunks, CourseDetailedDTO course, ObjectMapper om, int maxChars)
            throws JsonProcessingException {
        String desc = course.getDescription();
        if (desc == null || desc.isBlank()) {
            return;
        }
        Map<String, Object> m = baseIdentity(course);
        m.put("description", desc);
        String json = om.writeValueAsString(m);
        if (json.length() <= maxChars) {
            chunks.add(json);
            return;
        }
        String baseJson = om.writeValueAsString(baseIdentity(course));
        int overhead = baseJson.length() + 48;
        int budget = Math.max(256, maxChars - overhead);
        for (int i = 0, part = 0; i < desc.length(); i += budget, part++) {
            Map<String, Object> partMap = baseIdentity(course);
            partMap.put("descriptionPartIndex", part);
            partMap.put("description", desc.substring(i, Math.min(desc.length(), i + budget)));
            chunks.add(om.writeValueAsString(partMap));
        }
    }

    private static void addRelationsChunk(List<String> chunks, CourseDetailedDTO course, ObjectMapper om, int maxChars)
            throws JsonProcessingException {
        Map<String, Object> m = baseIdentity(course);
        if (course.getPreviousCourse() != null) {
            m.put("previousCourse", course.getPreviousCourse());
        }
        if (course.getNextCourse() != null) {
            m.put("nextCourse", course.getNextCourse());
        }
        if (m.size() > 2) {
            String json = om.writeValueAsString(m);
            if (json.length() <= maxChars) {
                chunks.add(json);
            } else {
                if (course.getPreviousCourse() != null) {
                    Map<String, Object> p = baseIdentity(course);
                    p.put("previousCourse", course.getPreviousCourse());
                    chunks.add(om.writeValueAsString(p));
                }
                if (course.getNextCourse() != null) {
                    Map<String, Object> n = baseIdentity(course);
                    n.put("nextCourse", course.getNextCourse());
                    chunks.add(om.writeValueAsString(n));
                }
            }
        }
        addCollectionChunk(chunks, course, om, maxChars, "relatedCourses", course.getRelatedCourses());
    }

    private static void addSyllabusChunks(List<String> chunks, CourseDetailedDTO course, ObjectMapper om, int maxChars)
            throws JsonProcessingException {
        List<SyllabusResponse> roots = course.getSyllabus();
        if (roots == null || roots.isEmpty()) {
            return;
        }
        batchSyllabusNodes(chunks, course, roots, om, maxChars, null);
    }

    private static void batchSyllabusNodes(
            List<String> chunks,
            CourseDetailedDTO course,
            List<SyllabusResponse> nodes,
            ObjectMapper om,
            int maxChars,
            SyllabusResponse parentContext
    ) throws JsonProcessingException {
        List<SyllabusResponse> batch = new ArrayList<>();
        for (SyllabusResponse node : nodes) {
            batch.add(node);
            String json = serializeSyllabusBatch(course, batch, om, parentContext);
            if (json.length() > maxChars) {
                batch.remove(batch.size() - 1);
                if (!batch.isEmpty()) {
                    chunks.add(serializeSyllabusBatch(course, batch, om, parentContext));
                    batch.clear();
                }
                String singleJson = serializeSyllabusBatch(course, List.of(node), om, parentContext);
                if (singleJson.length() <= maxChars) {
                    chunks.add(singleJson);
                } else if (node.getChildren() != null && !node.getChildren().isEmpty()) {
                    batchSyllabusNodes(chunks, course, node.getChildren(), om, maxChars, node);
                } else {
                    chunks.add(singleJson);
                }
                batch.clear();
            }
        }
        if (!batch.isEmpty()) {
            chunks.add(serializeSyllabusBatch(course, batch, om, parentContext));
        }
    }

    private static String serializeSyllabusBatch(
            CourseDetailedDTO course,
            List<SyllabusResponse> slice,
            ObjectMapper om,
            SyllabusResponse parentContext
    ) throws JsonProcessingException {
        Map<String, Object> m = baseIdentity(course);
        m.put("syllabus", slice);
        if (parentContext != null) {
            m.put("syllabusParentModuleId", parentContext.getId());
            m.put("syllabusParentModuleName", parentContext.getName());
        }
        return om.writeValueAsString(m);
    }

    private static void addCollectionChunk(
            List<String> chunks,
            CourseDetailedDTO course,
            ObjectMapper om,
            int maxChars,
            String fieldName,
            Object collection
    ) throws JsonProcessingException {
        if (collection == null) {
            return;
        }
        if (collection instanceof List<?> list) {
            if (list.isEmpty()) {
                return;
            }
            batchGenericList(chunks, course, fieldName, list, om, maxChars);
            return;
        }
        if (collection instanceof Set<?> set) {
            if (set.isEmpty()) {
                return;
            }
            batchGenericList(chunks, course, fieldName, new ArrayList<>(set), om, maxChars);
        }
    }

    private static void batchGenericList(
            List<String> chunks,
            CourseDetailedDTO course,
            String fieldName,
            List<?> items,
            ObjectMapper om,
            int maxChars
    ) throws JsonProcessingException {
        List<Object> batch = new ArrayList<>();
        for (Object item : items) {
            batch.add(item);
            String json = serializeListBatch(course, fieldName, batch, om);
            if (json.length() > maxChars) {
                batch.remove(batch.size() - 1);
                if (!batch.isEmpty()) {
                    chunks.add(serializeListBatch(course, fieldName, batch, om));
                    batch.clear();
                }
                chunks.add(serializeListBatch(course, fieldName, List.of(item), om));
                batch.clear();
            }
        }
        if (!batch.isEmpty()) {
            chunks.add(serializeListBatch(course, fieldName, batch, om));
        }
    }

    private static String serializeListBatch(CourseDetailedDTO course, String fieldName, List<?> slice, ObjectMapper om)
            throws JsonProcessingException {
        Map<String, Object> m = baseIdentity(course);
        m.put(fieldName, slice);
        return om.writeValueAsString(m);
    }

    private static void tryEmitOrSliceMeta(
            List<String> chunks,
            CourseDetailedDTO course,
            Map<String, Object> payload,
            ObjectMapper om,
            int maxChars
    ) throws JsonProcessingException {
        String json = om.writeValueAsString(payload);
        if (json.length() <= maxChars) {
            chunks.add(json);
            return;
        }
        Object metaDesc = payload.remove("metaDescription");
        Object metaTitle = payload.remove("metaTitle");
        json = om.writeValueAsString(payload);
        if (json.length() <= maxChars) {
            chunks.add(json);
        } else {
            log.warn("ActionLog.CourseJsonChunker.coreChunkStillLarge length={} maxChars={}", json.length(), maxChars);
            chunks.add(json);
        }
        if (metaTitle != null) {
            Map<String, Object> extra = baseIdentity(course);
            extra.put("metaTitle", metaTitle);
            String metaTitleJson = om.writeValueAsString(extra);
            if (metaTitleJson.length() <= maxChars) {
                chunks.add(metaTitleJson);
            } else {
                emitTextSlices(chunks, course, om, maxChars, "metaTitle", String.valueOf(metaTitle));
            }
        }
        if (metaDesc != null) {
            emitTextSlices(chunks, course, om, maxChars, "metaDescription", String.valueOf(metaDesc));
        }
    }

    private static void emitTextSlices(
            List<String> chunks,
            CourseDetailedDTO course,
            ObjectMapper om,
            int maxChars,
            String fieldName,
            String text
    ) throws JsonProcessingException {
        if (text == null || text.isEmpty()) {
            return;
        }
        Map<String, Object> probe = baseIdentity(course);
        probe.put(fieldName, text);
        if (om.writeValueAsString(probe).length() <= maxChars) {
            chunks.add(om.writeValueAsString(probe));
            return;
        }
        String baseJson = om.writeValueAsString(baseIdentity(course));
        int overhead = baseJson.length() + fieldName.length() + 64;
        int budget = Math.max(256, maxChars - overhead);
        for (int i = 0, part = 0; i < text.length(); i += budget, part++) {
            Map<String, Object> partMap = baseIdentity(course);
            partMap.put(fieldName + "PartIndex", part);
            partMap.put(fieldName, text.substring(i, Math.min(text.length(), i + budget)));
            chunks.add(om.writeValueAsString(partMap));
        }
    }

    private static void putIfPresent(Map<String, Object> m, String key, Object value) {
        if (value == null) {
            return;
        }
        if (value instanceof String s && s.isBlank()) {
            return;
        }
        if (value instanceof Set<?> set && set.isEmpty()) {
            return;
        }
        if (value instanceof List<?> list && list.isEmpty()) {
            return;
        }
        m.put(key, value);
    }
}
