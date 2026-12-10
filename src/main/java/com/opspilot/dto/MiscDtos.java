package com.opspilot.dto;

import com.opspilot.enums.NotificationType;

import java.time.Instant;

public final class MiscDtos {
    private MiscDtos() { }

    public record NotificationDto(Long id, String title, String message, NotificationType type, boolean read,
                                  Long incidentId, Instant createdAt) { }

    public record AuditDto(Long id, String actorUsername, String action, String entityType, Long entityId,
                           String details, String ip, Instant createdAt) { }

    /** Read-only runtime configuration shown on the Settings page. */
    public record SettingsDto(String applicationVersion, long duplicateWindowMinutes, long slaCheckIntervalSeconds,
                              long escalationIntervalMinutes, int maxEscalationLevel, boolean simulationEnabled,
                              long simulationIntervalSeconds, long jwtExpirationMinutes) { }
}
