package com.tomato.tomato_backend;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.tomato.tomato_backend.entity.OrderStatus;

class OrderStatusTest {

    @Test
    void allowsTheNormalFlow() {
        assertTrue(OrderStatus.PLACED.canMoveTo(OrderStatus.ACCEPTED));
        assertTrue(OrderStatus.ACCEPTED.canMoveTo(OrderStatus.READY));
        assertTrue(OrderStatus.READY.canMoveTo(OrderStatus.PICKED_UP));
        assertTrue(OrderStatus.PICKED_UP.canMoveTo(OrderStatus.DELIVERED));
    }

    @Test
    void rejectsSkippingAndGoingBack() {
        assertFalse(OrderStatus.PLACED.canMoveTo(OrderStatus.DELIVERED));
        assertFalse(OrderStatus.READY.canMoveTo(OrderStatus.ACCEPTED));
        assertFalse(OrderStatus.PICKED_UP.canMoveTo(OrderStatus.CANCELLED));
        assertFalse(OrderStatus.DELIVERED.canMoveTo(OrderStatus.CANCELLED));
    }
}
