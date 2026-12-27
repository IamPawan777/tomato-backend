package com.tomato.tomato_backend.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** One row for every webhook event already processed. */
@Entity
@Table(name = "payment_events")
public class PaymentEvent {

    @Id
    @Column(name = "event_id", length = 100)
    private String eventId;

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Column(name = "received_at", nullable = false)
    private Instant receivedAt = Instant.now();

    protected PaymentEvent() {
    }

    public PaymentEvent(String eventId, Long orderId) {
        this.eventId = eventId;
        this.orderId = orderId;
    }
}
