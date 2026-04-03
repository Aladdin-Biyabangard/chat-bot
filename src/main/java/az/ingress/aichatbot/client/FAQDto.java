package az.ingress.aichatbot.client;

import lombok.Data;

import java.util.Set;

@Data
public class FAQDto {
    private String id;
    private String question;
    private String answer;
    private Set<String> tags;
    private String type;
}
