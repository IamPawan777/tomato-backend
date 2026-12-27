package com.tomato.tomato_backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record EvalActorsRequest(
        @Min(0) @Max(1000) int riders,
        @Min(0) @Max(1000) int restaurants,
        @Min(0) @Max(1000) int customers,
        @NotNull @Valid Point near,
        @JsonProperty("rider_capacity") @Min(1) @Max(10) Integer riderCapacity) {

    public record Point(
            @NotNull @DecimalMin("-85") @DecimalMax("85") Double lat,
            @NotNull @DecimalMin("-180") @DecimalMax("180") Double lng) {
    }
}
