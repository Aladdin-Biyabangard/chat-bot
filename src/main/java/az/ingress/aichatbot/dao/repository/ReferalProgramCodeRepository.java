package az.ingress.aichatbot.dao.repository;

import az.ingress.aichatbot.dao.entity.ReferalProgramCodeEntity;
import az.ingress.aichatbot.dao.entity.ReferalProgramEntity;
import az.ingress.aichatbot.dao.entity.UserEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ReferalProgramCodeRepository extends JpaRepository<ReferalProgramCodeEntity, Long> {

    Optional<ReferalProgramCodeEntity> findByCode(String code);

    Optional<ReferalProgramCodeEntity> findByReferalProgramAndReferrer(
            ReferalProgramEntity referalProgram,
            UserEntity referrer);
}
