package az.ingress.aichatbot.model;

import lombok.Getter;
import lombok.Setter;

/**
 * Əl ilə əlavə edilən tək vektor sənədi.
 * <p>
 * Ya yalnız {@code content} (ümumi mətn), ya da hər ikisi {@code question} və {@code answer} (FAQ tipli).
 */
@Getter
@Setter
public class ManualKnowledgeItem {

    /**
     * Boş ola bilər — o zaman yalnız ümumi axtarışda (kurs filteri olmadan) tapılır.
     */
    private String courseId;

    /**
     * Sualsız ümumi kontekst (məsələn kurs haqqında əlavə qeyd).
     */
    private String content;

    private String question;
    private String answer;
}
