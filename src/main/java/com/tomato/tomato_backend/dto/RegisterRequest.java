package com.tomato.tomato_backend.dto;

import com.tomato.tomato_backend.entity.Role;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** lat/lng are required only for restaurants. */
public record RegisterRequest(
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Email @Size(max = 150) String email,
        @NotBlank @Size(min = 8, max = 72) String password,
        @NotNull Role role,
        @DecimalMin("-85") @DecimalMax("85") Double lat,
        @DecimalMin("-180") @DecimalMax("180") Double lng) {
}
