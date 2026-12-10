package com.opspilot.dto;

import com.opspilot.validation.StrongPassword;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AuthDtos {
    private AuthDtos() { }

    public record LoginRequest(@NotBlank @Size(max = 50) String username,
                               @NotBlank @Size(max = 100) String password) { }

    public record LoginResponse(String token, String tokenType, long expiresInSeconds, UserDtos.UserDto user) { }

    public record ChangePasswordRequest(@NotBlank String currentPassword,
                                        @NotBlank @StrongPassword String newPassword) { }

    public record ProfileUpdateRequest(@NotBlank @Size(max = 120) String fullName,
                                       @NotBlank @Email @Size(max = 150) String email) { }
}
