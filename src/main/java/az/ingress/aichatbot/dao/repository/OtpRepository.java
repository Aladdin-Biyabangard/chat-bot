package az.ingress.aichatbot.dao.repository;


import az.ingress.aichatbot.dao.entity.OtpEntity;
import az.ingress.aichatbot.model.auth.OtpPurpose;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface OtpRepository extends JpaRepository<OtpEntity, Long> {

    Optional<OtpEntity> findFirstByEmailAndPurposeAndUsedFalseOrderByCreatedAtDesc(String email, OtpPurpose purpose);

    Optional<OtpEntity> findByCodeAndEmailAndPurposeAndUsedFalse(Integer otpCode, String email, OtpPurpose purpose);
}
