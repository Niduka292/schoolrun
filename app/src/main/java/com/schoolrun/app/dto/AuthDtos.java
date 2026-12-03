package com.schoolrun.app.dto;

import com.schoolrun.app.enums.AccountStatus;
import com.schoolrun.app.enums.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.Set;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record RegisterRequest(
            @NotBlank @Size(max = 100) String firstName,
            @NotBlank @Size(max = 100) String lastName,
            @NotBlank @Email String email,
            @NotBlank @Size(max = 30) String phoneNumber,
            @NotBlank @Size(min = 8, max = 100) String password,
            @NotEmpty Set<Role> roles
    ) {
    }

    public record LoginRequest(
            @NotBlank @Email String email,
            @NotBlank String password
    ) {
    }

    public record RefreshTokenRequest(
            @NotBlank String refreshToken
    ) {
    }

    public record AuthResponse(
            String accessToken,
            String refreshToken,
            String tokenType,
            long expiresInSeconds,
            UserProfileResponse user
    ) {
    }

    public record UserProfileResponse(
            Long userId,
            String firstName,
            String lastName,
            String email,
            String phoneNumber,
            AccountStatus accountStatus,
            Set<Role> roles,
            Instant createdAt,
            Instant updatedAt
    ) {
    }

    public record UpdateUserProfileRequest(
            @Size(max = 100) String firstName,
            @Size(max = 100) String lastName,
            @Size(max = 30) String phoneNumber
    ) {
    }
}
