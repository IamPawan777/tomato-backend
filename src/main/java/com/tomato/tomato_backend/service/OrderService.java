package com.tomato.tomato_backend.service;

import com.tomato.tomato_backend.dto.CreateOrderRequest;
import com.tomato.tomato_backend.dto.OrderResponse;
import com.tomato.tomato_backend.entity.OrderStatus;
import com.tomato.tomato_backend.security.CurrentUser;

public interface OrderService {

    /** created is false when the same Idempotency-Key was already used. */
    record CreateResult(OrderResponse order, boolean created) {
    }

    CreateResult create(Long customerId, String idempotencyKey, CreateOrderRequest request);

    OrderResponse get(Long orderId, CurrentUser user);

    OrderResponse updateStatus(Long orderId, OrderStatus next, CurrentUser user);
}
