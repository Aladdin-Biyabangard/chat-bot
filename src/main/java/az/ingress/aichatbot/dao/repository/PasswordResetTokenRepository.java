package az.ingress.aichatbot.dao.repository;

import az.ingress.aichatbot.dao.entity.PasswordResetTokenEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetTokenEntity, Long> {

    Optional<PasswordResetTokenEntity> findPasswordResetTokenByEmailAndCode(String email, String code);

    Optional<PasswordResetTokenEntity> findByEmailAndVerifiedTrue(String email);

    void deleteAllByEmail(String email);
}