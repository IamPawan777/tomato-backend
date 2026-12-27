package com.tomato.tomato_backend.support;

import java.time.Duration;
import java.time.Instant;

import org.springframework.stereotype.Component;

import com.tomato.tomato_backend.entity.Order;
import com.tomato.tomato_backend.entity.OrderStatus;

/** Fixed rules on real data: how long has the order been in its current status? */
@Component
public class DelayClassifier {

    public DelayReason classify(Order order, boolean riderOnline, Instant now) {
        Duration inStatus = Duration.between(order.getStatusChangedAt(), now);
        OrderStatus status = order.getStatus();

        if (status == OrderStatus.DELIVERED || status == OrderStatus.CANCELLED) {
            return DelayReason.NOT_DELAYED;
        }
        if (order.getRiderId() != null && !riderOnline) {
            return DelayReason.RIDER_UNREACHABLE;
        }
        return switch (status) {
            case PLACED -> !longerThan(inStatus, 3) ? DelayReason.NOT_DELAYED
                    : order.isPaid() ? DelayReason.RESTAURANT_NOT_ACCEPTED : DelayReason.PAYMENT_PENDING;
            case ACCEPTED -> longerThan(inStatus, 15) ? DelayReason.KITCHEN_SLOW : DelayReason.NOT_DELAYED;
            case READY -> order.getRiderId() == null
                    ? (longerThan(inStatus, 3) ? DelayReason.NO_RIDER_AVAILABLE : DelayReason.NOT_DELAYED)
                    : (longerThan(inStatus, 10) ? DelayReason.PICKUP_SLOW : DelayReason.NOT_DELAYED);
            case PICKED_UP -> longerThan(inStatus, 30) ? DelayReason.DELIVERY_SLOW : DelayReason.NOT_DELAYED;
            case DELIVERED, CANCELLED -> DelayReason.NOT_DELAYED;
        };
    }

    private boolean longerThan(Duration duration, int minutes) {
        return duration.compareTo(Duration.ofMinutes(minutes)) > 0;
    }
}
