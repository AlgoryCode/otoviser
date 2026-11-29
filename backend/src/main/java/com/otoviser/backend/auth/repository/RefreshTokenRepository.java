package com.otoviser.backend.auth.repository;

import com.otoviser.backend.auth.model.RefreshToken;
import com.otoviser.backend.auth.model.RevokeReason;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    @EntityGraph(attributePaths = "user")
    Optional<RefreshToken> findByTokenHash(String tokenHash);

    /** One live token per open session: the account's signed-in devices. */
    @Query("select t from RefreshToken t where t.user.id = :userId and t.revokedAt is null and t.expiresAt > :now"
            + " order by t.createdAt desc")
    List<RefreshToken> findLiveForUser(@Param("userId") Long userId, @Param("now") Instant now);

    @Query("select count(t) > 0 from RefreshToken t where t.sessionId = :sessionId and t.revokedAt is null"
            + " and t.expiresAt > :now")
    boolean existsLiveInSession(@Param("sessionId") String sessionId, @Param("now") Instant now);

    @Query("select distinct t.revokeReason from RefreshToken t where t.sessionId = :sessionId"
            + " and t.revokeReason is not null")
    List<RevokeReason> revokeReasonsInSession(@Param("sessionId") String sessionId);

    @Query("select distinct t.sessionId from RefreshToken t where t.user.id = :userId and t.revokedAt is null")
    List<String> openSessionIds(@Param("userId") Long userId);

    @Modifying(flushAutomatically = true)
    @Query("update RefreshToken t set t.revokedAt = :now, t.revokeReason = :reason"
            + " where t.sessionId = :sessionId and t.revokedAt is null")
    int revokeSession(@Param("sessionId") String sessionId, @Param("now") Instant now, @Param("reason") RevokeReason reason);

    @Modifying(flushAutomatically = true)
    @Query("update RefreshToken t set t.revokedAt = :now, t.revokeReason = :reason"
            + " where t.user.id = :userId and t.revokedAt is null")
    int revokeAllForUser(@Param("userId") Long userId, @Param("now") Instant now, @Param("reason") RevokeReason reason);

    @Modifying
    @Query("delete from RefreshToken t where t.expiresAt < :now")
    int deleteExpired(@Param("now") Instant now);
}
