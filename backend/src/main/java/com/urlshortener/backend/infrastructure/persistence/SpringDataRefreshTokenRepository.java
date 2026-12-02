package com.urlshortener.backend.infrastructure.persistence;

import jakarta.persistence.LockModeType;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SpringDataRefreshTokenRepository extends JpaRepository<RefreshTokenEntity, Long> {

    @Modifying(clearAutomatically = true)
    @Query("UPDATE  RefreshTokenEntity t SET t.usedAt = :now WHERE t.tokenHash = :tokenHash"
            + " AND t.usedAt IS NULL  AND t.revokedAt IS NULL AND t.expiresAt > :now")
    int markUsed(@Param("tokenHash") String tokenHash, @Param("now") ZonedDateTime now);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE  RefreshTokenEntity t SET t.revokedAt = :now WHERE t.familyId = :familyId AND t.revokedAt IS NULL")
    int revokeFamily(@Param("familyId") UUID familyId, @Param("now") ZonedDateTime now);

    Optional<RefreshTokenEntity> findByTokenHash(String tokenHash);

    @Modifying(clearAutomatically = true)
    @Query("DELETE FROM RefreshTokenEntity t WHERE t.expiresAt < :cutoff")
    int deleteExpiredBefore(@Param("cutoff") ZonedDateTime cutoff);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(
            "SELECT t FROM RefreshTokenEntity t WHERE t.familyId = :familyId AND t.usedAt IS NULL AND t.revokedAt IS NULL")
    List<RefreshTokenEntity> lockValidTokens(@Param("familyId") UUID familyId);
}
