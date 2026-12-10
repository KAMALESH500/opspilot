package com.opspilot.controller;

import com.opspilot.dto.AlertDtos.*;
import com.opspilot.dto.CommonDtos.PageResponse;
import com.opspilot.enums.AlertCategory;
import com.opspilot.enums.Severity;
import com.opspilot.service.AlertService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/** Alert ingestion API. Monitoring tools call POST /api/alerts with a bearer token of an ADMIN or ENGINEER account. */
@RestController
@RequestMapping("/api/alerts")
public class AlertController {
    private final AlertService alerts;

    public AlertController(AlertService alerts) { this.alerts = alerts; }

    @GetMapping
    public PageResponse<AlertDto> list(@RequestParam(defaultValue = "0") int page,
                                       @RequestParam(defaultValue = "10") int size,
                                       @RequestParam(required = false) String search,
                                       @RequestParam(required = false) Long serviceId,
                                       @RequestParam(required = false) AlertCategory category,
                                       @RequestParam(required = false) Severity severity,
                                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return alerts.list(search, serviceId, category, severity, from, to, page, size);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','ENGINEER')")
    public AlertIngestResult ingest(@Valid @RequestBody AlertRequest request) { return alerts.ingest(request); }

    @GetMapping("/scenarios")
    public List<ScenarioDto> scenarios() { return alerts.scenarios(); }

    @PostMapping("/simulate")
    @PreAuthorize("hasAnyRole('ADMIN','ENGINEER')")
    public List<AlertIngestResult> simulate(@Valid @RequestBody SimulateRequest request) { return alerts.simulate(request); }

    @GetMapping("/{id}")
    public AlertDto get(@PathVariable Long id) { return alerts.get(id); }
}
