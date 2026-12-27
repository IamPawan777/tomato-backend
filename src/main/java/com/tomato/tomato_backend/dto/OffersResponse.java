package com.tomato.tomato_backend.dto;

import java.time.Instant;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

public record OffersResponse(List<Item> offers) {

    public record Item(
            @JsonProperty("offer_id") Long offerId,
            @JsonProperty("order_id") Long orderId,
            @JsonProperty("expires_at") Instant expiresAt) {
    }
}
