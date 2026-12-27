package com.tomato.tomato_backend.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.tomato.tomato_backend.entity.Order;
import com.tomato.tomato_backend.entity.OrderItem;
import com.tomato.tomato_backend.entity.OrderStatus;

public record OrderResponse(
        Long id,
        OrderStatus status,
        BigDecimal total,
        boolean paid,
        @JsonProperty("customer_id") Long customerId,
        @JsonProperty("restaurant_id") Long restaurantId,
        @JsonProperty("rider_id") Long riderId,
        List<OrderItem> items,
        @JsonProperty("created_at") Instant createdAt) {

    public static OrderResponse from(Order order) {
        return new OrderResponse(order.getId(), order.getStatus(), order.getTotal(), order.isPaid(),
                order.getCustomerId(), order.getRestaurantId(), order.getRiderId(),
                List.copyOf(order.getItems()), order.getCreatedAt());
    }
}
