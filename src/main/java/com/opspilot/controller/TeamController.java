package com.opspilot.controller;

import com.opspilot.dto.TeamDtos.TeamDto;
import com.opspilot.dto.TeamDtos.TeamRequest;
import com.opspilot.service.TeamService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/teams")
public class TeamController {
    private final TeamService teams;

    public TeamController(TeamService teams) { this.teams = teams; }

    @GetMapping
    public List<TeamDto> list() { return teams.list(); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public TeamDto create(@Valid @RequestBody TeamRequest request) { return teams.create(request); }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public TeamDto update(@PathVariable Long id, @Valid @RequestBody TeamRequest request) { return teams.update(id, request); }
}
