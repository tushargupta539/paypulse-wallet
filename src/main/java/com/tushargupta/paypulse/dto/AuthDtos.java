package com.tushargupta.paypulse.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class AuthDtos {

    private AuthDtos() {}

    public record RegisterRequest(
            @NotBlank(message = "Full name is required")
            @Size(min = 2, max = 120)
            String fullName,

            @NotBlank(message = "Email is required")
            @Email(message = "Provide a valid email")
            String email,

            @NotBlank(message = "Phone number is required")
            @Pattern(regexp = "^[0-9+\\-]{8,15}$", message = "Phone must be 8-15 digits")
            String phone,

            @NotBlank(message = "Password is required")
            @Size(min = 6, max = 64, message = "Password must be 6-64 characters")
            String password
    ) {}

    public record LoginRequest(
            @NotBlank @Email String email,
            @NotBlank String password
    ) {}

    public record UserProfileResponse(
            Long id,
            String fullName,
            String email,
            String phone,
            String role,
            String kycStatus
    ) {}

    public record AuthResponse(
            String token,
            String tokenType,
            long expiresInMs,
            UserProfileResponse user
    ) {}
}
