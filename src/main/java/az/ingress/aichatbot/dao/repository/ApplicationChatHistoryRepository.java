package az.ingress.aichatbot.dao.repository;

import az.ingress.aichatbot.dao.entity.ApplicationChatHistoryEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ApplicationChatHistoryRepository extends JpaRepository<ApplicationChatHistoryEntity, Long> {

    Optional<ApplicationChatHistoryEntity> findTop1LastByUserIdOrderByCreatedAtDesc(String userId);

    List<ApplicationChatHistoryEntity> findTop5ByUserIdOrderByCreatedAtDesc(String userId);

    List<ApplicationChatHistoryEntity> findByUserIdOrderByIdDesc(String userId, Pageable pageable);

    List<ApplicationChatHistoryEntity> findByUserIdAndIdLessThanOrderByIdDesc(String userId, Long id, Pageable pageable);
}
