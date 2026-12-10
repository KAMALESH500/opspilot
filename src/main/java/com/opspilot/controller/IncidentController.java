package com.opspilot.controller;

import com.opspilot.dto.CommonDtos.PageResponse;
import com.opspilot.dto.IncidentDtos.*;
import com.opspilot.enums.AlertCategory;
import com.opspilot.enums.IncidentStatus;
import com.opspilot.enums.Priority;
import com.opspilot.service.IncidentService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/incidents")
public class IncidentController {
    private final IncidentService incidents;

    public IncidentController(IncidentService incidents) { this.incidents = incidents; }

    @GetMapping
    public PageResponse<IncidentDto> list(@RequestParam(defaultValue = "0") int page,
                                          @RequestParam(defaultValue = "10") int size,
                                          @RequestParam(defaultValue = "createdAt") String sort,
                                          @RequestParam(defaultValue = "desc") String dir,
                                          @RequestParam(required = false) String search,
                                          @RequestParam(required = false) Priority priority,
                                          @RequestParam(required = false) IncidentStatus status,
                                          @RequestParam(required = false) Long serviceId,
                                          @RequestParam(required = false) Long engineerId,
                                          @RequestParam(required = false) Long teamId,
                                          @RequestParam(required = false) AlertCategory category,
                                          @RequestParam(required = false) Boolean assignedToMe,
                                          @RequestParam(required = false) Boolean openOnly,
                                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        IncidentFilter filter = new IncidentFilter(search, priority, status, serviceId, engineerId, teamId, assignedToMe, openOnly, from, to, category);
        return incidents.search(filter, page, size, sort, dir);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','ENGINEER')")
    public IncidentDto create(@Valid @RequestBody IncidentCreateRequest request) { return incidents.create(request); }

    @GetMapping("/{id}")
    public IncidentDetailDto get(@PathVariable Long id) { return incidents.get(id); }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','ENGINEER')")
    public IncidentDto update(@PathVariable Long id, @Valid @RequestBody IncidentUpdateRequest request) { return incidents.update(id, request); }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('ADMIN','ENGINEER')")
    public IncidentDto changeStatus(@PathVariable Long id, @Valid @RequestBody StatusUpdateRequest request) { return incidents.changeStatus(id, request); }

    @PatchMapping("/{id}/assign")
    @PreAuthorize("hasRole('ADMIN')")
    public IncidentDto assign(@PathVariable Long id, @Valid @RequestBody AssignRequest request) { return incidents.assign(id, request); }

    @PostMapping("/{id}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','ENGINEER')")
    public void addComment(@PathVariable Long id, @Valid @RequestBody CommentRequest request) { incidents.addComment(id, request); }

    @PostMapping("/{id}/reassign-request")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('ENGINEER')")
    public void requestReassignment(@PathVariable Long id, @Valid @RequestBody ReassignRequest request) { incidents.requestReassignment(id, request); }

    @GetMapping("/{id}/history")
    public List<HistoryDto> history(@PathVariable Long id) { return incidents.history(id); }
}
