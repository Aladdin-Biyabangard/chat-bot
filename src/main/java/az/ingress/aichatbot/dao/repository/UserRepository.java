package az.ingress.aichatbot.dao.repository;

import az.ingress.aichatbot.dao.entity.EntityStatus;
import az.ingress.aichatbot.dao.entity.UserEntity;
import jakarta.transaction.Transactional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface UserRepository extends JpaRepository<UserEntity, Long>, JpaSpecificationExecutor<UserEntity> {

    long count();

    @EntityGraph(attributePaths = "roles")
    Optional<UserEntity> findByEmail(String email);

    @EntityGraph(attributePaths = "roles")
    Optional<UserEntity> findByEmailAndStatus(String email, EntityStatus status);

    @Modifying
    @Transactional
    @Query("UPDATE UserEntity u SET u.status=:status WHERE u.email=:email")
    void updateUserStatus(String email, EntityStatus status);

    boolean existsByEmailAndStatus(String email, EntityStatus status);
}
