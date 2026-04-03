package az.ingress.aichatbot.ai;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AIApplicationFormRequest {
    private String courseId;
    private String userId;
    private String customMessage;
    private String language;
}