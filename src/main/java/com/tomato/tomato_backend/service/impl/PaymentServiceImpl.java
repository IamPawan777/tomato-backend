package com.tomato.tomato_backend.service.impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tomato.tomato_backend.dto.PaymentWebhookEvent;
import com.tomato.tomato_backend.entity.Order;
import com.tomato.tomato_backend.entity.OrderStatus;
import com.tomato.tomato_backend.entity.PaymentEvent;
import com.tomato.tomato_backend.exception.ApiException;
import com.tomato.tomato_backend.repository.OrderRepository;
import com.tomato.tomato_backend.repository.PaymentEventRepository;
import com.tomato.tomato_backend.service.PaymentService;

@Service
public class PaymentServiceImpl implements PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentServiceImpl.class);
    private static final String SUCCEEDED = "payment.succeeded";

    private final OrderRepository orders;
    private final PaymentEventRepository events;

    public PaymentServiceImpl(OrderRepository orders, PaymentEventRepository events) {
        this.orders = orders;
        this.events = events;
    }

    @Override
    @Transactional
    public String handle(PaymentWebhookEvent event) {
        if (!SUCCEEDED.equals(event.type())) {
            return "ignored";
        }
        // Lock the order first: the same event arriving twice is then handled one at a time.
        Order order = orders.findByIdForUpdate(event.data().orderId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND",
                        "Order does not exist"));
        if (events.existsById(event.id())) {
            return "duplicate";
        }
        if (event.data().amount().compareTo(order.getTotal()) != 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "AMOUNT_MISMATCH",
                    "Amount does not match the order total");
        }
        events.save(new PaymentEvent(event.id(), order.getId()));
        if (order.getStatus() == OrderStatus.CANCELLED) {
            log.warn("Payment received for cancelled order {}: needs a refund", order.getId());
        }
        order.markPaid();
        return "processed";
    }
}
