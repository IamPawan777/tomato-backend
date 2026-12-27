package com.tomato.tomato_backend.event;

import com.tomato.tomato_backend.entity.OrderStatus;

/** Published inside a transaction; listeners run after it commits. */
public record OrderChangedEvent(Long orderId, OrderStatus status) {
}
