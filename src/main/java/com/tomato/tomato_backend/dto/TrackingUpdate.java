package com.tomato.tomato_backend.dto;

import java.time.Instant;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.tomato.tomato_backend.entity.OrderStatus;

/** One live event. rider_location is null until a rider is assigned and online. */
public record TrackingUpdate(
        @JsonProperty("order_id") Long orderId,
        OrderStatus status,
        @JsonProperty("rider_id") Long riderId,
        @JsonProperty("rider_location") LocationResponse riderLocation,
        @JsonProperty("eta_seconds") Integer etaSeconds,
        Instant at) {
}
