package az.ingress.aichatbot.model.chat;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatHistoryPageResponse {

    private List<ChatHistoryMessageResponse> messages;
    private String courseId;
    private Long nextBeforeId;
    private boolean hasMore;
}
