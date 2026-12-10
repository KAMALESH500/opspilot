package com.opspilot.security;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory revocation list. JWTs are stateless, so "logout" and "user deactivated / password changed"
 * are implemented by remembering revoked token ids and per-user cut-off times.
 * (Single-instance only; use Redis for a multi-instance deployment.)
 */
@Component
public class TokenBlacklist {
    private final Map<String, Instant> revokedTokens = new ConcurrentHashMap<>();   // jti -> token expiry
    private final Map<String, Instant> userCutoff = new ConcurrentHashMap<>();      // username -> reject tokens issued before

    public void revokeToken(String jti, Instant expiresAt) {
        if (jti != null) revokedTokens.put(jti, expiresAt == null ? Instant.now().plus(1, ChronoUnit.DAYS) : expiresAt);
    }

    public void revokeUser(String username) {
        userCutoff.put(username.toLowerCase(Locale.ROOT), Instant.now().truncatedTo(ChronoUnit.SECONDS));
    }

    public boolean isRevoked(Jwt jwt) {
        if (jwt.getId() != null && revokedTokens.containsKey(jwt.getId())) return true;
        String sub = jwt.getSubject();
        if (sub == null) return false;
        Instant cutoff = userCutoff.get(sub.toLowerCase(Locale.ROOT));
        return cutoff != null && jwt.getIssuedAt() != null && jwt.getIssuedAt().isBefore(cutoff);
    }

    @Scheduled(fixedDelay = 600_000, initialDelay = 600_000)
    void purgeExpired() {
        Instant now = Instant.now();
        revokedTokens.entrySet().removeIf(e -> e.getValue().isBefore(now));
    }
}
