package com.tomato.tomato_backend.service.impl;

import java.time.Instant;
import java.util.Objects;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.tomato.tomato_backend.dto.OffersResponse;
import com.tomato.tomato_backend.dto.OrderResponse;
import com.tomato.tomato_backend.entity.Offer;
import com.tomato.tomato_backend.entity.OfferStatus;
import com.tomato.tomato_backend.entity.Order;
import com.tomato.tomato_backend.entity.OrderStatus;
import com.tomato.tomato_backend.event.OrderChangedEvent;
import com.tomato.tomato_backend.exception.ApiException;
import com.tomato.tomato_backend.repository.OfferRepository;
import com.tomato.tomato_backend.repository.OrderRepository;
import com.tomato.tomato_backend.repository.RiderRepository;
import com.tomato.tomato_backend.service.OfferService;

@Service
public class OfferServiceImpl implements OfferService {

    private final OfferRepository offers;
    private final OrderRepository orders;
    private final RiderRepository riders;
    private final ApplicationEventPublisher publisher;

    public OfferServiceImpl(OfferRepository offers, OrderRepository orders, RiderRepository riders,
            ApplicationEventPublisher publisher) {
        this.offers = offers;
        this.orders = orders;
        this.riders = riders;
        this.publisher = publisher;
    }

    @Override
    @Transactional(readOnly = true)
    public OffersResponse openOffers(Long riderId) {
        return new OffersResponse(offers.findOpenForRider(riderId, Instant.now()).stream()
                .map(o -> new OffersResponse.Item(o.getId(), o.getOrderId(), o.getExpiresAt()))
                .toList());
    }

    /**
     * Double assignment is prevented twice:
     * 1. the order row is locked, so only one accept (or cancel) runs at a time for an order;
     * 2. the rider's slot is taken with a conditional UPDATE, so capacity can never be passed.
     */
    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public OrderResponse accept(Long riderId, Long offerId) {
        Long orderId = offers.findById(offerId)
                .filter(o -> o.getRiderId().equals(riderId))
                .map(Offer::getOrderId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "OFFER_NOT_FOUND",
                        "Offer does not exist"));

        Order order = orders.findByIdForUpdate(orderId).orElseThrow();
        Offer offer = offers.findById(offerId).orElseThrow();

        if (offer.getStatus() == OfferStatus.ACCEPTED && Objects.equals(order.getRiderId(), riderId)) {
            return OrderResponse.from(order); // same accept sent twice
        }
        if (!offer.isOpen(Instant.now())) {
            throw new ApiException(HttpStatus.CONFLICT, "OFFER_EXPIRED", "This offer has expired");
        }
        if (order.getStatus() != OrderStatus.READY || order.getRiderId() != null) {
            throw new ApiException(HttpStatus.CONFLICT, "ORDER_NOT_AVAILABLE", "This order is no longer available");
        }
        if (riders.takeSlot(riderId) == 0) {
            throw new ApiException(HttpStatus.CONFLICT, "RIDER_FULL", "You are already carrying your maximum");
        }
        order.assignRider(riderId);
        offer.accept();
        publisher.publishEvent(new OrderChangedEvent(order.getId(), order.getStatus()));
        return OrderResponse.from(order);
    }
}
