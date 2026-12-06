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

    // 只撤銷還能用的 token：用過的不改，所以它的 revoked_at 可能留 NULL。
    // 欄位意義：used_at = 已換過新；revoked_at = 沒換過新、被強制作廢。
    // 能不能用要看三個條件（同 markUsed 的 WHERE），單看 revoked_at 會判斷錯。
    // 不要拿掉 used_at IS NULL：同一張 token 並發重放時，等過鎖的 markUsed 雖然回 0 列，
    // 仍鎖著那張用過的列；這裡再去鎖它就會和那個交易互等（deadlock）。
    @Modifying(clearAutomatically = true)
    @Query("UPDATE  RefreshTokenEntity t SET t.revokedAt = :now WHERE t.familyId = :familyId"
            + " AND t.usedAt IS NULL AND t.revokedAt IS NULL")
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
