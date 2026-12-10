package com.opspilot.dto;

import com.opspilot.enums.Role;
import com.opspilot.validation.StrongPassword;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class UserDtos {
    private UserDtos() { }

    public record UserDto(Long id, String username, String email, String fullName, Role role,
                          Long teamId, String teamName, boolean active, Instant createdAt) { }

    public record UserCreateRequest(
            @NotBlank @Size(min = 3, max = 50) @Pattern(regexp = "[A-Za-z0-9._-]+", message = "Only letters, digits, '.', '_' and '-' are allowed") String username,
            @NotBlank @Email @Size(max = 150) String email,
            @NotBlank @StrongPassword String password,
            @NotBlank @Size(max = 120) String fullName,
            @NotNull Role role,
            Long teamId,
            Boolean active) { }

    /** All fields optional; only non-null values are applied. */
    public record UserUpdateRequest(
            @Email @Size(max = 150) String email,
            @Size(max = 120) String fullName,
            Role role,
            Long teamId,
            Boolean clearTeam,
            Boolean active,
            @StrongPassword String password) { }

    /** Minimal engineer info for dropdowns (available to every signed-in user). */
    public record EngineerOption(Long id, String fullName, Long teamId, String teamName) { }
}
