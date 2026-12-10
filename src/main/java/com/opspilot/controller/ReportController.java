package com.opspilot.controller;

import com.opspilot.dto.ReportDtos.IncidentReport;
import com.opspilot.dto.ReportDtos.ReportFilter;
import com.opspilot.dto.SlaDtos.SlaStatsDto;
import com.opspilot.enums.AlertCategory;
import com.opspilot.enums.Priority;
import com.opspilot.service.ReportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

@RestController
@RequestMapping("/api/reports")
public class ReportController {
    private final ReportService reports;

    public ReportController(ReportService reports) { this.reports = reports; }

    @GetMapping("/incidents")
    public IncidentReport incidents(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                    @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                    @RequestParam(required = false) Priority priority,
                                    @RequestParam(required = false) AlertCategory category,
                                    @RequestParam(required = false) Long serviceId,
                                    @RequestParam(required = false) Long teamId) {
        return reports.build(new ReportFilter(from, to, priority, category, serviceId, teamId));
    }

    @GetMapping("/sla")
    public SlaStatsDto sla(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                           @RequestParam(required = false) Priority priority,
                           @RequestParam(required = false) AlertCategory category,
                           @RequestParam(required = false) Long serviceId,
                           @RequestParam(required = false) Long teamId) {
        return reports.slaReport(new ReportFilter(from, to, priority, category, serviceId, teamId));
    }

    /** type = incidents | sla | teams */
    @GetMapping("/export")
    public ResponseEntity<byte[]> export(@RequestParam(defaultValue = "incidents") String type,
                                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                         @RequestParam(required = false) Priority priority,
                                         @RequestParam(required = false) AlertCategory category,
                                         @RequestParam(required = false) Long serviceId,
                                         @RequestParam(required = false) Long teamId) {
        byte[] body = reports.exportCsv(type, new ReportFilter(from, to, priority, category, serviceId, teamId));
        String safeType = type.replaceAll("[^a-zA-Z]", "");
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(new MediaType("text", "csv", StandardCharsets.UTF_8));
        headers.setContentDisposition(ContentDisposition.attachment().filename("opspilot-" + safeType + "-" + LocalDate.now() + ".csv").build());
        return ResponseEntity.ok().headers(headers).body(body);
    }
}
