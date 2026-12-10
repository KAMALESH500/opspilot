package com.opspilot.service;

import com.opspilot.dto.AlertDtos.AlertRequest;
import com.opspilot.dto.AlertDtos.ScenarioDto;
import com.opspilot.enums.AlertCategory;
import com.opspilot.enums.Severity;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

/** Test alert generator: realistic failure scenarios used by the Alerts page and the optional random generator. */
@Component
public class AlertSimulator {
    public record Scenario(String code, String label, String serviceName, AlertCategory category, Severity severity, String description) { }

    private static final List<Scenario> SCENARIOS = List.of(
            new Scenario("PAYMENT_API_DOWN", "Payment API unavailable", "Payment Gateway API", AlertCategory.API, Severity.CRITICAL, "Payment API unavailable"),
            new Scenario("DB_CONNECTION_FAILURE", "Database connection failure", "Customer Database", AlertCategory.DATABASE, Severity.CRITICAL, "Database connection failure: connection pool exhausted"),
            new Scenario("AUTH_LATENCY", "Authentication latency spike", "Authentication Service", AlertCategory.API, Severity.HIGH, "Authentication service latency above threshold"),
            new Scenario("ORDER_SERVICE_CRASH", "Order service crash loop", "Order Processing Service", AlertCategory.APPLICATION, Severity.HIGH, "Order processing service crashed and is restarting"),
            new Scenario("VPN_PACKET_LOSS", "VPN packet loss", "Corporate VPN Gateway", AlertCategory.NETWORK, Severity.MEDIUM, "Packet loss detected on VPN gateway"),
            new Scenario("WAF_BRUTE_FORCE", "Brute force attack detected", "Web Application Firewall", AlertCategory.SECURITY, Severity.HIGH, "Brute force login attempts detected from multiple IPs"),
            new Scenario("NOTIFICATION_BACKLOG", "Notification queue backlog", "Notification Service", AlertCategory.APPLICATION, Severity.MEDIUM, "Notification delivery queue backlog growing"),
            new Scenario("REPORTING_SLOW", "Reporting queries slow", "Internal Reporting System", AlertCategory.APPLICATION, Severity.LOW, "Reporting system slow query warnings"));

    public List<ScenarioDto> scenarios() {
        return SCENARIOS.stream().map(s -> new ScenarioDto(s.code(), s.label(), s.serviceName(), s.category(), s.severity(), s.description())).toList();
    }

    public Optional<Scenario> byCode(String code) {
        return SCENARIOS.stream().filter(s -> s.code().equalsIgnoreCase(code)).findFirst();
    }

    public Scenario random() {
        return SCENARIOS.get(ThreadLocalRandom.current().nextInt(SCENARIOS.size()));
    }

    /** The description is identical for every repetition of a scenario, so repeated alerts correlate to one incident. */
    public AlertRequest toRequest(Scenario s) {
        Map<String, String> metadata = new LinkedHashMap<>();
        metadata.put("scenario", s.code());
        metadata.put("host", "sim-node-" + ThreadLocalRandom.current().nextInt(1, 9));
        metadata.put("region", "ap-south-1");
        return new AlertRequest(null, s.serviceName(), s.category(), s.description(), s.severity(), "OpsPilot Simulator", Instant.now(), metadata);
    }
}
