package az.ingress.aichatbot.model.chat;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatHistoryMessageResponse {

    private Long id;
    private String userMessage;
    private String botMessage;
    private LocalDateTime createdAt;
}
