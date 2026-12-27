package com.tomato.tomato_backend.dto;

import com.fasterxml.jackson.annotation.JsonAlias;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

public record LocationRequest(
        @JsonAlias("latitude") @NotNull @DecimalMin("-85") @DecimalMax("85") Double lat,
        @JsonAlias({ "lon", "longitude" }) @NotNull @DecimalMin("-180") @DecimalMax("180") Double lng) {
}
