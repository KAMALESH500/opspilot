package com.opspilot.service;

import com.opspilot.config.AppProperties;
import com.opspilot.dto.AuthDtos.*;
import com.opspilot.entity.User;
import com.opspilot.exception.BadRequestException;
import com.opspilot.exception.ForbiddenException;
import com.opspilot.mapper.EntityMapper;
import com.opspilot.repository.UserRepository;
import com.opspilot.security.CurrentUser;
import com.opspilot.security.JwtService;
import com.opspilot.security.TokenBlacklist;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Login, logout, profile and password change (Module 1). Includes a simple brute-force lockout. */
@Service
public class AuthService {
    private static final int MAX_FAILURES = 5;
    private static final Duration LOCK_TIME = Duration.ofMinutes(5);

    private record Attempts(int failures, Instant lockedUntil) { }

    private final Map<String, Attempts> attempts = new ConcurrentHashMap<>();
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwtService;
    private final TokenBlacklist blacklist;
    private final AuditService audit;
    private final CurrentUser currentUser;
    private final EntityMapper mapper;
    private final AppProperties props;

    public AuthService(UserRepository users, PasswordEncoder encoder, JwtService jwtService, TokenBlacklist blacklist,
                       AuditService audit, CurrentUser currentUser, EntityMapper mapper, AppProperties props) {
        this.users = users;
        this.encoder = encoder;
        this.jwtService = jwtService;
        this.blacklist = blacklist;
        this.audit = audit;
        this.currentUser = currentUser;
        this.mapper = mapper;
        this.props = props;
    }

    @Transactional
    public LoginResponse login(LoginRequest req) {
        String key = req.username().trim().toLowerCase(Locale.ROOT);
        Attempts a = attempts.get(key);
        if (a != null && a.lockedUntil() != null && a.lockedUntil().isAfter(Instant.now())) {
            throw new ForbiddenException("Too many failed login attempts. Try again in a few minutes.");
        }
        User user = users.findByUsernameIgnoreCase(key).orElse(null);
        if (user == null || !user.isActive() || !encoder.matches(req.password(), user.getPasswordHash())) {
            attempts.merge(key, new Attempts(1, null), (old, n) -> {
                int f = old.failures() + 1;
                return new Attempts(f, f >= MAX_FAILURES ? Instant.now().plus(LOCK_TIME) : null);
            });
            throw new BadCredentialsException("Invalid username or password");
        }
        attempts.remove(key);
        JwtService.IssuedToken token = jwtService.issue(user);
        audit.logAs(user, "LOGIN", "User", user.getId(), "User signed in");
        long expiresIn = Duration.between(Instant.now(), token.expiresAt()).getSeconds();
        return new LoginResponse(token.value(), "Bearer", expiresIn, mapper.toDto(user));
    }

    @Transactional
    public void logout(Jwt jwt) {
        blacklist.revokeToken(jwt.getId(), jwt.getExpiresAt());
        audit.log("LOGOUT", "User", currentUser.find().map(User::getId).orElse(null), "User signed out");
    }

    @Transactional(readOnly = true)
    public com.opspilot.dto.UserDtos.UserDto me() {
        return mapper.toDto(currentUser.require());
    }

    @Transactional
    public com.opspilot.dto.UserDtos.UserDto updateProfile(ProfileUpdateRequest r) {
        User me = currentUser.require();
        if (users.existsByEmailIgnoreCaseAndIdNot(r.email().trim(), me.getId())) throw new BadRequestException("Email is already in use");
        me.setFullName(r.fullName().trim());
        me.setEmail(r.email().trim());
        users.save(me);
        audit.log("PROFILE_UPDATED", "User", me.getId(), "Profile updated");
        return mapper.toDto(me);
    }

    @Transactional
    public void changePassword(ChangePasswordRequest r) {
        User me = currentUser.require();
        if (!encoder.matches(r.currentPassword(), me.getPasswordHash())) throw new BadRequestException("Current password is incorrect");
        if (encoder.matches(r.newPassword(), me.getPasswordHash())) throw new BadRequestException("New password must differ from the current password");
        me.setPasswordHash(encoder.encode(r.newPassword()));
        users.save(me);
        blacklist.revokeUser(me.getUsername());          // every existing token of this user becomes invalid
        audit.log("PASSWORD_CHANGED", "User", me.getId(), "Password changed");
    }

    public long tokenLifetimeMinutes() { return props.jwt().expirationMinutes(); }
}
