package com.opspilot.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/** Typed view of the "opspilot.*" block in application.yml. */
@ConfigurationProperties(prefix = "opspilot")
public record AppProperties(Jwt jwt, Duplicate duplicate, Sla sla, Simulation simulation, Seed seed, Cors cors) {
    public record Jwt(String secret, long expirationMinutes) { }
    public record Duplicate(long windowMinutes) { }
    public record Sla(long checkIntervalSeconds, long escalationIntervalMinutes, int maxEscalationLevel) { }
    public record Simulation(boolean enabled, long intervalSeconds) { }
    public record Seed(boolean enabled) { }
    public record Cors(List<String> allowedOrigins) { }
}
