package com.opspilot.controller;

import com.opspilot.dto.CommonDtos.LabelValue;
import com.opspilot.dto.DashboardDtos.*;
import com.opspilot.service.DashboardService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {
    private final DashboardService dashboard;

    public DashboardController(DashboardService dashboard) { this.dashboard = dashboard; }

    @GetMapping("/summary")
    public SummaryDto summary() { return dashboard.summary(); }

    @GetMapping("/my-summary")
    @PreAuthorize("hasAnyRole('ADMIN','ENGINEER')")
    public MySummaryDto mySummary() { return dashboard.mySummary(); }

    @GetMapping("/incident-trends")
    public List<TrendPoint> trends(@RequestParam(defaultValue = "14") int days) { return dashboard.trends(days); }

    @GetMapping("/priority-distribution")
    public List<LabelValue> priorityDistribution() { return dashboard.priorityDistribution(); }

    @GetMapping("/status-distribution")
    public List<LabelValue> statusDistribution() { return dashboard.statusDistribution(); }

    @GetMapping("/category-distribution")
    public List<LabelValue> categoryDistribution() { return dashboard.categoryDistribution(); }

    @GetMapping("/team-workload")
    public List<TeamWorkload> teamWorkload() { return dashboard.teamWorkload(); }

    @GetMapping("/service-health")
    public List<ServiceHealthDto> serviceHealth() { return dashboard.serviceHealth(); }

    @GetMapping("/recent-activity")
    public List<ActivityDto> recentActivity() { return dashboard.recentActivity(); }
}
