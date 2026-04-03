package az.ingress.aichatbot.dao.repository;

import az.ingress.aichatbot.dao.entity.RefreshTokenEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface RefreshTokenRepository extends JpaRepository<RefreshTokenEntity, Long> {

    /**
     * Finds a refresh token by its UUID (regardless of revocation/expiry status).
     * Used for reuse detection — if a revoked token is presented, it signals theft.
     */
    Optional<RefreshTokenEntity> findByToken(String token);

    /**
     * Revokes ALL refresh tokens for a given user.
     * Used when token reuse (theft) is detected — invalidate the entire token family.
     */
    @Modifying
    @Query("UPDATE RefreshTokenEntity r SET r.revoked = true WHERE r.user.id = :userId AND r.revoked = false")
    void revokeAllByUserId(@Param("userId") Long userId);

    /**
     * Deletes refresh tokens that are either revoked or expired.
     * Called by scheduled cleanup to prevent unbounded table growth.
     */
    @Modifying
    @Query("DELETE FROM RefreshTokenEntity r WHERE r.revoked = true OR r.expiresAt < :now")
    int deleteRevokedAndExpired(@Param("now") LocalDateTime now);
}
