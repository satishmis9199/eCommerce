
package com.e_commerce.eCommerce.repository;

import com.e_commerce.eCommerce.entity.PreAuthToken;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface PreAuthTokenRepository
        extends JpaRepository<PreAuthToken, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT p FROM PreAuthToken p
        WHERE p.tokenHash = :tokenHash
        AND p.tenantId = :tenantId
        AND p.expiresAt > :now
        AND p.consumedAt IS NULL
    """)
    Optional<PreAuthToken> findValidToken(
            @Param("tokenHash") String tokenHash,
            @Param("tenantId") String tenantId,
            @Param("now") LocalDateTime now
    );

    @Modifying
    @Query("""
        DELETE FROM PreAuthToken p
        WHERE p.expiresAt < :now
        OR p.consumedAt < :cleanupTime
    """)
    int deleteExpiredTokens(
            @Param("now") LocalDateTime now,
            @Param("cleanupTime") LocalDateTime cleanupTime
    );
}
