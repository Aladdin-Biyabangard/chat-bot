package az.ingress.aichatbot.ai;

public interface AIInformationResponseService {

    /**
     * @param languageRule how the model must choose answer language (full sentence for the system prompt)
     */
    String buildPrompt(String context, String userQuestion, String languageRule);
}
