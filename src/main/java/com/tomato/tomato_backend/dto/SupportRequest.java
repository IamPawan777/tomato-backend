package com.tomato.tomato_backend.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** order_id is optional; without it the customer's latest order is used. */
public record SupportRequest(
        @NotBlank @Size(max = 500) String question,
        @JsonProperty("order_id") @JsonAlias("orderId") Long orderId) {
}
