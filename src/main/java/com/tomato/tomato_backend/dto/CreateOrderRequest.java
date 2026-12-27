package com.tomato.tomato_backend.dto;

import java.math.BigDecimal;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** drop is optional; without it the restaurant's location is used. */
public record CreateOrderRequest(
        @JsonProperty("restaurant_id") @JsonAlias("restaurantId") @NotNull Long restaurantId,
        @NotEmpty @Size(max = 50) List<@Valid @NotNull Item> items,
        @Valid Point drop) {

    public record Item(
            @NotBlank @Size(max = 100) String name,
            @Min(1) @Max(100) int quantity,
            @NotNull @DecimalMin("0.01") @DecimalMax("100000") BigDecimal price) {
    }

    public record Point(
            @NotNull @DecimalMin("-85") @DecimalMax("85") Double lat,
            @NotNull @DecimalMin("-180") @DecimalMax("180") Double lng) {
    }
}
