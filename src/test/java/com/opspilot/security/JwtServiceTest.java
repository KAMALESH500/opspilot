package com.opspilot.security;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.opspilot.config.AppProperties;
import com.opspilot.entity.User;
import com.opspilot.enums.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private static final String SECRET = "unit-test-secret-which-is-at-least-32-bytes-long";

    private JwtService service;
    private JwtDecoder decoder;
    private User user;

    @BeforeEach
    void setUp() {
        SecretKey key = new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        AppProperties props = new AppProperties(new AppProperties.Jwt(SECRET, 60), new AppProperties.Duplicate(30),
                new AppProperties.Sla(30, 30, 3), new AppProperties.Simulation(false, 60), new AppProperties.Seed(false),
                new AppProperties.Cors(List.of("*")));
        service = new JwtService(new NimbusJwtEncoder(new ImmutableSecret<>(key)), props);
        decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        user = new User();
        user.setId(7L);
        user.setUsername("engineer");
        user.setRole(Role.ENGINEER);
    }

    @Test
    void issuedTokenCarriesSubjectRoleAndUniqueId() {
        var issued = service.issue(user);
        Jwt jwt = decoder.decode(issued.value());
        assertEquals("engineer", jwt.getSubject());
        assertEquals("ENGINEER", jwt.getClaimAsString("role"));
        assertNotNull(jwt.getId());
        assertTrue(issued.expiresAt().isAfter(Instant.now()));
        assertNotEquals(jwt.getId(), decoder.decode(service.issue(user).value()).getId());
    }

    @Test
    void tamperedTokenIsRejected() {
        String token = service.issue(user).value();
        String tampered = token.substring(0, token.length() - 3) + (token.endsWith("AAA") ? "BBB" : "AAA");
        assertThrows(JwtException.class, () -> decoder.decode(tampered));
    }

    private static Jwt tokenIssuedAt(String jti, String subject, Instant issuedAt) {
        return Jwt.withTokenValue("x").header("alg", "HS256").jti(jti).subject(subject)
                .issuedAt(issuedAt).expiresAt(issuedAt.plusSeconds(3600)).build();
    }

    @Test
    void blacklistRevokesASingleTokenById() {
        TokenBlacklist blacklist = new TokenBlacklist();
        Jwt jwt = decoder.decode(service.issue(user).value());
        assertFalse(blacklist.isRevoked(jwt));
        blacklist.revokeToken(jwt.getId(), jwt.getExpiresAt());
        assertTrue(blacklist.isRevoked(jwt));
    }

    @Test
    void blacklistRevokesAllOlderTokensOfAUserButNotNewerOnes() {
        TokenBlacklist blacklist = new TokenBlacklist();
        blacklist.revokeUser("Engineer");
        assertTrue(blacklist.isRevoked(tokenIssuedAt("old", "engineer", Instant.now().minusSeconds(120))));
        assertFalse(blacklist.isRevoked(tokenIssuedAt("new", "engineer", Instant.now().plusSeconds(120))));
        assertFalse(blacklist.isRevoked(tokenIssuedAt("other", "admin", Instant.now().minusSeconds(120))));
    }
}
