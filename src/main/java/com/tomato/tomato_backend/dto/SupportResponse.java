package com.tomato.tomato_backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.tomato.tomato_backend.support.DelayReason;
import com.tomato.tomato_backend.entity.OrderStatus;

/** source is "ai" or "template" (used when the AI is unavailable or its answer failed the check). */
public record SupportResponse(
        String answer,
        @JsonProperty("order_id") Long orderId,
        OrderStatus status,
        @JsonProperty("delay_reason") DelayReason delayReason,
        @JsonProperty("eta_minutes") Integer etaMinutes,
        String source) {
}
