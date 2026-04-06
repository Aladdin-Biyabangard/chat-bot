package az.ingress.aichatbot.dao.repository;

import az.ingress.aichatbot.dao.entity.ReferalRewardTierEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ReferalRewardTierRepository extends JpaRepository<ReferalRewardTierEntity, Long> {

    List<ReferalRewardTierEntity> findAllByOrderByDisplayOrderAscPointsThresholdAsc();
}
