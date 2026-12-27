package com.tomato.tomato_backend.dto;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record PaymentWebhookEvent(
        @NotBlank @Size(max = 100) String id,
        @NotBlank String type,
        @NotNull @Valid Data data) {

    public record Data(
            @JsonProperty("order_id") @NotNull Long orderId,
            @NotNull BigDecimal amount) {
    }
}
