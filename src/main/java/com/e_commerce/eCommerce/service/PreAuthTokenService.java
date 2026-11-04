
package com.e_commerce.eCommerce.service;

import com.e_commerce.eCommerce.entity.PreAuthToken;
import com.e_commerce.eCommerce.repository.PreAuthTokenRepository;

import lombok.RequiredArgsConstructor;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.scheduling.annotation.Scheduled;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;

import java.time.LocalDateTime;
import java.util.Base64;

@Service
@Slf4j
@RequiredArgsConstructor
public class PreAuthTokenService {

    private final PreAuthTokenRepository repository;

    private static final SecureRandom SECURE_RANDOM =
            new SecureRandom();

    private static final int TOKEN_EXPIRY_MINUTES = 5;

    private static final int MAX_FAILED_ATTEMPTS = 5;

    @Transactional
    public String generateToken(
            Long userId,
            String tenantId
    ) {
        log.info("Generating a Token");
        byte[] randomBytes = new byte[32];

        SECURE_RANDOM.nextBytes(randomBytes);

        String rawToken = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(randomBytes);

        String tokenHash = hashToken(rawToken);

        PreAuthToken preAuthToken = PreAuthToken.builder()
                .userId(userId)
                .tenantId(tenantId)
                .tokenHash(tokenHash)
                .expiresAt(
                        LocalDateTime.now()
                                .plusMinutes(TOKEN_EXPIRY_MINUTES)
                )
                .failedAttempts(0)
                .build();

        repository.save(preAuthToken);
        log.info("Raw Token Generated {}",rawToken);

        return rawToken;
    }

    @Transactional
    public PreAuthToken validateToken(
            String rawToken,
            String tenantId
    ) {

        if (rawToken == null || rawToken.isBlank()) {
            throw new IllegalArgumentException(
                    "Pre-authentication token is required."
            );
        }

        String tokenHash = hashToken(rawToken);

        PreAuthToken session = repository
                .findValidToken(
                        tokenHash,
                        tenantId,
                        LocalDateTime.now()
                )
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Invalid or expired authentication token."
                        )
                );

        if (session.getFailedAttempts() >= MAX_FAILED_ATTEMPTS) {
            throw new IllegalArgumentException(
                    "Maximum verification attempts exceeded."
            );
        }
         log.info(("token Validated"));
        return session;
    }

    @Transactional
    public void recordFailedAttempt(
            PreAuthToken session
    ) {

        int attempts = session.getFailedAttempts() + 1;

        session.setFailedAttempts(attempts);

        // Invalidate after maximum failed attempts
        if (attempts >= MAX_FAILED_ATTEMPTS) {
            session.setConsumedAt(LocalDateTime.now());
        }

        repository.save(session);
    }



    @Transactional
    public void consumeToken(
            PreAuthToken session
    ) {

        if (session.getConsumedAt() != null) {
            throw new IllegalArgumentException(
                    "Token already used."
            );
        }

        if (!session.getExpiresAt().isAfter(LocalDateTime.now())) {
            throw new IllegalArgumentException(
                    "Token expired."
            );
        }

        session.setConsumedAt(LocalDateTime.now());

        repository.save(session);
    }



    private String hashToken(String token) {

        try {

            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    token.getBytes(StandardCharsets.UTF_8)
            );

            return Base64.getEncoder()
                    .withoutPadding()
                    .encodeToString(hash);

        } catch (NoSuchAlgorithmException ex) {

            throw new IllegalStateException(
                    "SHA-256 algorithm unavailable.",
                    ex
            );
        }
    }

//    @Scheduled(cron = "0 0 * * * *")
    @Transactional
    public void cleanupExpiredTokens() {

        LocalDateTime now = LocalDateTime.now();

        LocalDateTime cleanupTime = now.minusDays(1);

        int deleted = repository.deleteExpiredTokens(
                now,
                cleanupTime
        );

        if (deleted > 0) {
           log.info(
                    "Deleted " + deleted + " expired pre-auth tokens."
            );
        }
    }
}
