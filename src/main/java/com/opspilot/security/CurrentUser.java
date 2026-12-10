package com.opspilot.security;

import com.opspilot.entity.User;
import com.opspilot.exception.ForbiddenException;
import com.opspilot.repository.UserRepository;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** Resolves the signed-in user (from the JWT subject) to a database User. */
@Component
public class CurrentUser {
    private final UserRepository users;

    public CurrentUser(UserRepository users) { this.users = users; }

    public Optional<User> find() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) return Optional.empty();
        return users.findByUsernameIgnoreCase(auth.getName());
    }

    public User require() {
        return find().orElseThrow(() -> new ForbiddenException("Authentication required"));
    }

    /** Username of the signed-in user, or "system" for scheduled/background work. */
    public String usernameOrSystem() {
        return find().map(User::getUsername).orElse("system");
    }
}
