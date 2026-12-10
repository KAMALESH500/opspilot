package com.opspilot.controller;

import com.opspilot.config.AppProperties;
import com.opspilot.dto.MiscDtos.SettingsDto;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Read-only view of the runtime configuration (secrets are never included). */
@RestController
@RequestMapping("/api/settings")
public class SettingsController {
    private final AppProperties props;

    public SettingsController(AppProperties props) { this.props = props; }

    @GetMapping
    public SettingsDto get() {
        return new SettingsDto("1.0.0", props.duplicate().windowMinutes(), props.sla().checkIntervalSeconds(),
                props.sla().escalationIntervalMinutes(), props.sla().maxEscalationLevel(), props.simulation().enabled(),
                props.simulation().intervalSeconds(), props.jwt().expirationMinutes());
    }
}
