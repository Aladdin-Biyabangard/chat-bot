package az.ingress.aichatbot.service.chat;

import az.ingress.aichatbot.dao.entity.ApplicationChatHistoryEntity;
import az.ingress.aichatbot.dao.entity.UserEntity;
import az.ingress.aichatbot.dao.repository.ApplicationChatHistoryRepository;
import az.ingress.aichatbot.exceptions.UnauthorizedException;
import az.ingress.aichatbot.model.chat.ChatHistoryMessageResponse;
import az.ingress.aichatbot.model.chat.ChatHistoryPageResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

import static az.ingress.aichatbot.exceptions.ExceptionConstants.UNAUTHORIZED;

@Service
@RequiredArgsConstructor
public class ChatHistoryService {

    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;

    private final ApplicationChatHistoryRepository chatHistoryRepository;

    @Transactional(readOnly = true)
    public ChatHistoryPageResponse getHistoryPage(
            Authentication authentication,
            Integer size,
            Long beforeId
    ) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserEntity user)) {
            throw new UnauthorizedException(UNAUTHORIZED.getCode(), UNAUTHORIZED.formatMessage("unknown"));
        }
        String userId = String.valueOf(user.getId());
        int pageSize = Math.clamp(size == null ? DEFAULT_PAGE_SIZE : size, 1, MAX_PAGE_SIZE);
        var pageable = PageRequest.of(0, pageSize + 1);

        List<ApplicationChatHistoryEntity> batch = beforeId == null
                ? chatHistoryRepository.findByUserIdOrderByIdDesc(userId, pageable)
                : chatHistoryRepository.findByUserIdAndIdLessThanOrderByIdDesc(userId, beforeId, pageable);

        boolean hasMore = batch.size() > pageSize;
        List<ApplicationChatHistoryEntity> slice = hasMore ? batch.subList(0, pageSize) : batch;

        List<ChatHistoryMessageResponse> messages = new ArrayList<>(slice.size());
        for (int i = slice.size() - 1; i >= 0; i--) {
            messages.add(toResponse(slice.get(i)));
        }

        Long nextBeforeId = null;
        if (!slice.isEmpty() && hasMore) {
            nextBeforeId = slice.get(slice.size() - 1).getId();
        }

        String lastMessageCourseId = chatHistoryRepository
                .findTop1LastByUserIdOrderByCreatedAtDesc(userId)
                .map(ApplicationChatHistoryEntity::getCourseId).orElse(null);

        return ChatHistoryPageResponse.builder()
                .messages(messages)
                .courseId(lastMessageCourseId)
                .nextBeforeId(nextBeforeId)
                .hasMore(hasMore)
                .build();
    }

    private ChatHistoryMessageResponse toResponse(ApplicationChatHistoryEntity entity) {
        return ChatHistoryMessageResponse.builder()
                .id(entity.getId())
                .userMessage(entity.getUserMessage())
                .botMessage(entity.getBotResponse())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}
