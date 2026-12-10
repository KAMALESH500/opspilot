package com.opspilot.service;

import com.opspilot.dto.TeamDtos.TeamDto;
import com.opspilot.dto.TeamDtos.TeamRequest;
import com.opspilot.entity.Incident;
import com.opspilot.entity.Team;
import com.opspilot.exception.ConflictException;
import com.opspilot.exception.NotFoundException;
import com.opspilot.mapper.EntityMapper;
import com.opspilot.repository.IncidentRepository;
import com.opspilot.repository.TeamRepository;
import com.opspilot.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class TeamService {
    private final TeamRepository teams;
    private final UserRepository users;
    private final IncidentRepository incidents;
    private final AuditService audit;
    private final EntityMapper mapper;

    public TeamService(TeamRepository teams, UserRepository users, IncidentRepository incidents, AuditService audit, EntityMapper mapper) {
        this.teams = teams;
        this.users = users;
        this.incidents = incidents;
        this.audit = audit;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public List<TeamDto> list() { return teams.findAllByOrderByNameAsc().stream().map(this::toDto).toList(); }

    @Transactional
    public TeamDto create(TeamRequest r) {
        if (teams.existsByNameIgnoreCase(r.name().trim())) throw new ConflictException("A team with this name already exists");
        Team t = new Team();
        apply(t, r);
        t = teams.save(t);
        audit.log("TEAM_CREATED", "Team", t.getId(), t.getName());
        return toDto(t);
    }

    @Transactional
    public TeamDto update(Long id, TeamRequest r) {
        Team t = teams.findById(id).orElseThrow(() -> new NotFoundException("Team not found"));
        if (teams.existsByNameIgnoreCaseAndIdNot(r.name().trim(), id)) throw new ConflictException("A team with this name already exists");
        apply(t, r);
        t = teams.save(t);
        audit.log("TEAM_UPDATED", "Team", t.getId(), t.getName() + (t.isAvailable() ? "" : " (unavailable)"));
        return toDto(t);
    }

    private void apply(Team t, TeamRequest r) {
        t.setName(r.name().trim());
        t.setSpecialization(r.specialization());
        if (r.available() != null) t.setAvailable(r.available());
        if (r.maxCapacity() != null) t.setMaxCapacity(r.maxCapacity());
    }

    private TeamDto toDto(Team t) {
        return mapper.toDto(t, incidents.countByAssignedTeam_IdAndStatusNotIn(t.getId(), Incident.DONE_STATUSES), users.countByTeamIdAndActiveTrue(t.getId()));
    }
}
