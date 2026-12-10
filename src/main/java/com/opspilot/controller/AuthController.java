package com.opspilot.controller;

import com.opspilot.dto.AuthDtos.*;
import com.opspilot.dto.UserDtos.UserDto;
import com.opspilot.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

/** Authentication and the signed-in user's own profile. */
@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService auth;

    public AuthController(AuthService auth) { this.auth = auth; }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) { return auth.login(request); }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@AuthenticationPrincipal Jwt jwt) { auth.logout(jwt); }

    @GetMapping("/me")
    public UserDto me() { return auth.me(); }

    @PutMapping("/me")
    public UserDto updateProfile(@Valid @RequestBody ProfileUpdateRequest request) { return auth.updateProfile(request); }

    @PutMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@Valid @RequestBody ChangePasswordRequest request) { auth.changePassword(request); }
}
