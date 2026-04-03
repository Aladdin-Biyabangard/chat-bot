package az.ingress.aichatbot.service.ai;

import java.util.List;
import java.util.Locale;

/**
 * İstifadəçi EN/AZ/RU sorğu yaza bilər; indeksdəki chunk-lar həmin kursun dilinə uyğun (course-ms-də ayrıca sətirlər: -az, -ru, EN əsas id).
 * Embedding sorğusunu istifadəçi dilinə uyğun saxlamaq recall-u yaxşılaşdırır.
 */
public final class MultilingualRetrievalHints {

    private MultilingualRetrievalHints() {
    }

    public static String normalizeLang(String language) {
        if (language == null || language.isBlank()) {
            return "en";
        }
        String l = language.strip().toLowerCase(Locale.ROOT);
        if (l.startsWith("az")) {
            return "az";
        }
        if (l.startsWith("ru")) {
            return "ru";
        }
        return "en";
    }

    /**
     * courseId yalnız kurs sətirini seçir; vektor sorğusu isə həmin dildəki chunk-larla uyğun olmalıdır.
     */
    public static String fullCourseRetrievalQuery(String language) {
        return switch (normalizeLang(language)) {
            case "az" -> """
                    Kurs haqqında tam məlumat: ad və təsvir, öyrənmə məqsədləri və nəticələr, \
                    qabaqcıl biliklər və tələblər, üstünlüklər və faydalar, müəllimlər və tədris heyəti, \
                    tez-tez verilən suallar və cavablar, əlaqəli kurslar və tövsiyə olunan növbəti addımlar, \
                    müddət, səviyyə və format.""";
            case "ru" -> """
                    Полная информация о курсе: название и описание, цели обучения и результаты, \
                    предварительные требования и знания, преимущества и выгоды, преподаватели и состав курса, \
                    часто задаваемые вопросы и ответы, связанные курсы и рекомендуемые дальнейшие шаги, \
                    длительность, уровень и формат обучения.""";
            default -> """
                    Complete course information: title and description, learning objectives and outcomes, \
                    prerequisites and requirements, advantages and benefits, instructors and teaching staff, \
                    FAQ questions and answers, related courses and recommended next steps, duration, level, and format.""";
        };
    }

    public static String shortQuestionRetrievalHints(String language) {
        return switch (normalizeLang(language)) {
            case "az" -> " — kurs haqqında məlumat, tədris proqramı, qabaqcıl şərtlər, FAQ, müəllimlər.";
            case "ru" -> " — информация о курсе, учебная программа, предварительные требования, FAQ, преподаватели.";
            default -> " — course information, curriculum, prerequisites, FAQ, instructors.";
        };
    }

    /**
     * Kurs sətri identifikatorundan məzmun dili (metadata / filter üçün).
     */
    public static String contentLangFromCourseId(String courseId) {
        if (courseId == null) {
            return "en";
        }
        if (courseId.endsWith("-az")) {
            return "az";
        }
        if (courseId.endsWith("-ru")) {
            return "ru";
        }
        return "en";
    }

    /**
     * UI bəzən eyni məntiqi kursun başqa dil sətirinin id-sini göndərir; bəzən isə EN əsas id qalır.
     * course-ms: AZ/RU üçün id sonu {@code -az} / {@code -ru}, EN üçün bu sonluqlar olmur.
     */
    public static String alignCourseIdWithPreferredLanguage(String courseId, String language) {
        if (courseId == null || courseId.isBlank()) {
            return courseId;
        }
        String lang = normalizeLang(language);
        String base = stripLocaleSuffix(courseId);
        if ("en".equals(lang)) {
            return base;
        }
        return base + "-" + lang;
    }

    private static String stripLocaleSuffix(String courseId) {
        if (courseId.length() > 3 && courseId.endsWith("-az")) {
            return courseId.substring(0, courseId.length() - 3);
        }
        if (courseId.length() > 3 && courseId.endsWith("-ru")) {
            return courseId.substring(0, courseId.length() - 3);
        }
        return courseId;
    }

    /**
     * Sorğu parametri {@code language} yalnız kurs seçilmiş, sual yoxdursa istifadə olunur.
     */
    public static String answerLanguageRuleFromRequestLanguage(String requestLanguage) {
        String lang = normalizeLang(requestLanguage);
        return "Answer entirely in " + displayNameForLang(lang) + " (language code: " + lang + ").";
    }

    /**
     * Sual mətnindən dil siqnalı (retrieval / filter üçün); sorğudakı {@code language} əvəzinə.
     */
    public static String detectLangFromUserText(String text) {
        if (text == null || text.isBlank()) {
            return "en";
        }
        String t = text.strip();
        for (int i = 0; i < t.length(); ) {
            int cp = t.codePointAt(i);
            if (Character.UnicodeBlock.of(cp) == Character.UnicodeBlock.CYRILLIC) {
                return "ru";
            }
            i += Character.charCount(cp);
        }
        String lower = t.toLowerCase(Locale.ROOT);
        if (lower.indexOf('ə') >= 0 || lower.indexOf('ğ') >= 0) {
            return "az";
        }
        return "en";
    }

    /**
     * Sual varsa: biz dil adını demirik — model istifadəçi mesajından özü çıxarır.
     */
    public static String answerLanguageRuleFromQuestionText(String customMessage) {
        if (customMessage == null || customMessage.isBlank()) {
            return "Answer in English.";
        }
        return inferAnswerLanguageFromUserMessageRule();
    }

    /**
     * Sual mətni göndərilir; cavab dili üçün yalnız modelə mətnə əsasən qərar vermə tapşırılır.
     * Azərbaycan / ingilis / rusdan kənar dil olarsa, bu üçdən ən uyğununu seçmə qaydası saxlanılır.
     */
    public static String answerLanguageRuleAzEnRuFromQuestionText(String customMessage) {
        if (customMessage == null || customMessage.isBlank()) {
            return answerLanguageRuleFromRequestLanguage("en");
        }
        return inferAnswerLanguageFromUserMessageRule();
    }

    private static String inferAnswerLanguageFromUserMessageRule() {
        return """
                Infer which language the user is using from their question text alone, and write your \
                entire response in that same language. Do not name or label the language in your reply \
                unless the user explicitly asks.

                If the question is clearly not in Azerbaijani, English, or Russian, answer in whichever \
                of Azerbaijani, English, or Russian best matches the user's language and intent \
                (use English if unclear).""";
    }

    /**
     * Seçilmiş kurs üçün bütün dil sətirləri (course-ms: əsas id, -az, -ru) — vektor axtarışında \
     * tək dilə məhdudlaşdırmamaq üçün.
     */
    public static List<String> courseIdVariantsForMultilingualRetrieval(String courseId) {
        if (courseId == null || courseId.isBlank()) {
            return List.of();
        }
        String base = stripLocaleSuffix(courseId);
        return List.of(base, base + "-az", base + "-ru").stream().distinct().toList();
    }

    public static String displayNameForLang(String lang) {
        return switch (normalizeLang(lang)) {
            case "az" -> "Azerbaijani";
            case "ru" -> "Russian";
            default -> "English";
        };
    }
}
