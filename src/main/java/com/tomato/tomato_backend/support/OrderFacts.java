package com.tomato.tomato_backend.support;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.tomato.tomato_backend.entity.OrderStatus;

/** Everything the AI is allowed to say about an order. All of it comes from the database and Redis. */
public record OrderFacts(
        @JsonProperty("order_id") Long orderId,
        OrderStatus status,
        boolean paid,
        @JsonProperty("rider_assigned") boolean riderAssigned,
        @JsonProperty("eta_minutes") Integer etaMinutes,
        @JsonProperty("minutes_in_status") long minutesInStatus,
        @JsonProperty("delay_reason") DelayReason delayReason,
        @JsonProperty("delay_explanation") String delayExplanation) {
}
