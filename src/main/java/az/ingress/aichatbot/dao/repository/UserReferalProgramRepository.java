package az.ingress.aichatbot.dao.repository;

import az.ingress.aichatbot.dao.entity.EntityStatus;
import az.ingress.aichatbot.dao.entity.ReferalProgramEntity;
import az.ingress.aichatbot.dao.entity.UserEntity;
import az.ingress.aichatbot.dao.entity.UserReferalProgramEntity;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UserReferalProgramRepository extends JpaRepository<UserReferalProgramEntity, Long> {

    @EntityGraph(attributePaths = "invitedUser")
    Optional<UserReferalProgramEntity> findByReferalProgramAndReferralCodeAndInvitedUser(
            ReferalProgramEntity referalProgram,
            String referalCode, UserEntity user);

    Optional<UserReferalProgramEntity> findByInvitedUser(UserEntity user);

    boolean existsByReferalProgramAndReferrer(ReferalProgramEntity referalProgram, UserEntity referrer);

    int countByReferrerAndStatus(UserEntity user, EntityStatus status);

    int countByReferrerAndReferalProgramAndStatus(
            UserEntity referrer, ReferalProgramEntity referalProgram, EntityStatus status);

    @Query("""
            SELECT u FROM UserReferalProgramEntity u
            JOIN FETCH u.invitedUser i
            WHERE u.referrer = :referrer
              AND u.referalProgram.id = :programId
              AND u.referralCode = :referralCode
            ORDER BY i.createdAt DESC
            """)
    List<UserReferalProgramEntity> findInviteesByReferrerProgramAndCode(
            @Param("referrer") UserEntity referrer,
            @Param("programId") String programId,
            @Param("referralCode") String referralCode);
}
