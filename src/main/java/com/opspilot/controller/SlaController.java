package com.opspilot.controller;

import com.opspilot.dto.SlaDtos.SlaPolicyDto;
import com.opspilot.dto.SlaDtos.SlaPolicyRequest;
import com.opspilot.dto.SlaDtos.SlaStatsDto;
import com.opspilot.service.SlaPolicyService;
import com.opspilot.service.SlaService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/sla")
public class SlaController {
    private final SlaPolicyService policies;
    private final SlaService sla;

    public SlaController(SlaPolicyService policies, SlaService sla) {
        this.policies = policies;
        this.sla = sla;
    }

    @GetMapping
    public List<SlaPolicyDto> list() { return policies.list(); }

    @GetMapping("/stats")
    public SlaStatsDto stats() { return sla.stats(); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public SlaPolicyDto create(@Valid @RequestBody SlaPolicyRequest request) { return policies.create(request); }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public SlaPolicyDto update(@PathVariable Long id, @Valid @RequestBody SlaPolicyRequest request) { return policies.update(id, request); }
}
