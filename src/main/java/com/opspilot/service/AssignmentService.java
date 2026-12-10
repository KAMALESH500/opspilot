package com.opspilot.service;

import com.opspilot.entity.Incident;
import com.opspilot.entity.Team;
import com.opspilot.entity.User;
import com.opspilot.enums.AlertCategory;
import com.opspilot.enums.Priority;
import com.opspilot.enums.Role;
import com.opspilot.repository.IncidentRepository;
import com.opspilot.repository.TeamRepository;
import com.opspilot.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Chooses a team and an engineer for an incident (Module 6).
 *  1. Teams whose specialization equals the incident category and that are available.
 *  2. Prefer teams that actually have an active engineer, then (for P3/P4) teams below capacity,
 *     then the lowest load = open incidents / max capacity. P1/P2 may exceed capacity.
 *  3. No specialist team -> fall back to Application Support, then to any available team.
 *  4. Engineer = the team member with the lowest weighted workload (P1 counts 4 ... P4 counts 1).
 */
@Service
public class AssignmentService {

    public record Decision(Team team, User engineer, String reason) { }

    private final TeamRepository teams;
    private final UserRepository users;
    private final IncidentRepository incidents;

    public AssignmentService(TeamRepository teams, UserRepository users, IncidentRepository incidents) {
        this.teams = teams;
        this.users = users;
        this.incidents = incidents;
    }

    @Transactional(readOnly = true)
    public Decision decide(AlertCategory category, Priority priority) {
        List<Team> candidates = teams.findBySpecializationAndAvailableTrue(category);
        String reason = "Specialization match (" + category + ")";
        if (candidates.isEmpty()) {
            candidates = teams.findBySpecializationAndAvailableTrue(AlertCategory.APPLICATION);
            reason = "No available " + category + " specialist - fallback to Application Support";
            if (candidates.isEmpty()) {
                candidates = teams.findByAvailableTrue();
                reason = "No available specialist or Application Support team - fallback to least loaded team";
            }
        }
        if (candidates.isEmpty()) return new Decision(null, null, "No available team");

        Map<Long, List<User>> engineersByTeam = new HashMap<>();
        for (Team t : candidates) engineersByTeam.put(t.getId(), users.findByTeamIdAndRoleAndActiveTrue(t.getId(), Role.ENGINEER));

        boolean urgent = priority == Priority.P1 || priority == Priority.P2;
        Map<Long, Double> load = new HashMap<>();
        for (Team t : candidates) {
            long open = incidents.countByAssignedTeam_IdAndStatusNotIn(t.getId(), Incident.DONE_STATUSES);
            load.put(t.getId(), (double) open / Math.max(1, t.getMaxCapacity()));
        }

        Comparator<Team> order = Comparator.comparing((Team t) -> engineersByTeam.get(t.getId()).isEmpty());   // teams with engineers first
        if (!urgent) order = order.thenComparing(t -> load.get(t.getId()) >= 1.0);                              // P3/P4 respect capacity
        order = order.thenComparingDouble(t -> load.get(t.getId())).thenComparing(Team::getId);
        Team chosen = candidates.stream().min(order).orElseThrow();

        if (load.get(chosen.getId()) >= 1.0) reason += "; team at capacity, assigned anyway (" + priority + ")";
        User engineer = pickEngineer(engineersByTeam.get(chosen.getId()));
        return new Decision(chosen, engineer, reason + "; lowest load");
    }

    private User pickEngineer(List<User> engineers) {
        return engineers.stream()
                .min(Comparator.comparingInt(this::weightedWorkload).thenComparing(User::getId))
                .orElse(null);
    }

    private int weightedWorkload(User engineer) {
        return incidents.findByAssignedEngineer_IdAndStatusNotIn(engineer.getId(), Incident.DONE_STATUSES).stream()
                .mapToInt(i -> i.getPriority().getWorkloadWeight()).sum();
    }
}
