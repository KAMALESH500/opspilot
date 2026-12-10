package com.opspilot.service;

import com.opspilot.dto.UserDtos.*;
import com.opspilot.entity.Team;
import com.opspilot.entity.User;
import com.opspilot.enums.Role;
import com.opspilot.exception.BadRequestException;
import com.opspilot.exception.ConflictException;
import com.opspilot.exception.NotFoundException;
import com.opspilot.mapper.EntityMapper;
import com.opspilot.repository.TeamRepository;
import com.opspilot.repository.UserRepository;
import com.opspilot.security.CurrentUser;
import com.opspilot.security.TokenBlacklist;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Admin user management. "Delete" deactivates the account so history stays intact. */
@Service
public class UserService {
    private final UserRepository users;
    private final TeamRepository teams;
    private final PasswordEncoder encoder;
    private final TokenBlacklist blacklist;
    private final AuditService audit;
    private final CurrentUser currentUser;
    private final EntityMapper mapper;

    public UserService(UserRepository users, TeamRepository teams, PasswordEncoder encoder, TokenBlacklist blacklist,
                       AuditService audit, CurrentUser currentUser, EntityMapper mapper) {
        this.users = users;
        this.teams = teams;
        this.encoder = encoder;
        this.blacklist = blacklist;
        this.audit = audit;
        this.currentUser = currentUser;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public List<UserDto> list() { return users.findAllByOrderByFullNameAsc().stream().map(mapper::toDto).toList(); }

    @Transactional(readOnly = true)
    public UserDto get(Long id) { return mapper.toDto(find(id)); }

    @Transactional(readOnly = true)
    public List<EngineerOption> engineers() {
        return users.findByRoleAndActiveTrue(Role.ENGINEER).stream()
                .map(u -> new EngineerOption(u.getId(), u.getFullName(), u.getTeam() == null ? null : u.getTeam().getId(),
                        u.getTeam() == null ? null : u.getTeam().getName()))
                .sorted((a, b) -> a.fullName().compareToIgnoreCase(b.fullName())).toList();
    }

    @Transactional
    public UserDto create(UserCreateRequest r) {
        if (users.existsByUsernameIgnoreCase(r.username().trim())) throw new ConflictException("Username already exists");
        if (users.existsByEmailIgnoreCase(r.email().trim())) throw new ConflictException("Email already exists");
        User u = new User();
        u.setUsername(r.username().trim());
        u.setEmail(r.email().trim());
        u.setFullName(r.fullName().trim());
        u.setPasswordHash(encoder.encode(r.password()));
        u.setRole(r.role());
        u.setActive(r.active() == null || r.active());
        u.setTeam(resolveTeam(r.teamId(), r.role()));
        u = users.save(u);
        audit.log("USER_CREATED", "User", u.getId(), u.getUsername() + " (" + u.getRole() + ")");
        return mapper.toDto(u);
    }

    @Transactional
    public UserDto update(Long id, UserUpdateRequest r) {
        User u = find(id);
        User me = currentUser.require();
        boolean revoke = false;
        if (r.email() != null && !r.email().isBlank() && !r.email().trim().equalsIgnoreCase(u.getEmail())) {
            if (users.existsByEmailIgnoreCaseAndIdNot(r.email().trim(), id)) throw new ConflictException("Email already exists");
            u.setEmail(r.email().trim());
        }
        if (r.fullName() != null && !r.fullName().isBlank()) u.setFullName(r.fullName().trim());
        if (r.role() != null && r.role() != u.getRole()) {
            if (u.getId().equals(me.getId())) throw new BadRequestException("You cannot change your own role");
            guardLastAdmin(u);
            u.setRole(r.role());
            revoke = true;                                   // the role is inside the JWT, so old tokens must die
        }
        if (Boolean.TRUE.equals(r.clearTeam())) u.setTeam(null);
        else if (r.teamId() != null) u.setTeam(resolveTeam(r.teamId(), u.getRole()));
        if (r.active() != null && r.active() != u.isActive()) {
            if (!r.active()) {
                if (u.getId().equals(me.getId())) throw new BadRequestException("You cannot deactivate your own account");
                guardLastAdmin(u);
                revoke = true;
            }
            u.setActive(r.active());
        }
        if (r.password() != null && !r.password().isBlank()) {
            u.setPasswordHash(encoder.encode(r.password()));
            revoke = true;
        }
        u = users.save(u);
        if (revoke) blacklist.revokeUser(u.getUsername());
        audit.log("USER_UPDATED", "User", u.getId(), u.getUsername());
        return mapper.toDto(u);
    }

    @Transactional
    public void deactivate(Long id) {
        User u = find(id);
        if (u.getId().equals(currentUser.require().getId())) throw new BadRequestException("You cannot deactivate your own account");
        guardLastAdmin(u);
        u.setActive(false);
        users.save(u);
        blacklist.revokeUser(u.getUsername());
        audit.log("USER_DEACTIVATED", "User", u.getId(), u.getUsername());
    }

    private void guardLastAdmin(User u) {
        if (u.getRole() == Role.ADMIN && u.isActive() && users.countByRoleAndActiveTrue(Role.ADMIN) <= 1) {
            throw new BadRequestException("At least one active administrator is required");
        }
    }

    private Team resolveTeam(Long teamId, Role role) {
        if (teamId == null) return null;
        Team t = teams.findById(teamId).orElseThrow(() -> new NotFoundException("Team not found"));
        if (role == Role.VIEWER) throw new BadRequestException("Viewers cannot belong to a team");
        return t;
    }

    private User find(Long id) { return users.findById(id).orElseThrow(() -> new NotFoundException("User not found")); }
}
