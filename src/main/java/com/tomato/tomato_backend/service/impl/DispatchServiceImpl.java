package com.tomato.tomato_backend.service.impl;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.tomato.tomato_backend.dispatch.DispatchQueue;
import com.tomato.tomato_backend.entity.Offer;
import com.tomato.tomato_backend.entity.OfferStatus;
import com.tomato.tomato_backend.entity.Order;
import com.tomato.tomato_backend.entity.OrderStatus;
import com.tomato.tomato_backend.entity.Restaurant;
import com.tomato.tomato_backend.entity.Rider;
import com.tomato.tomato_backend.repository.OfferRepository;
import com.tomato.tomato_backend.repository.OrderRepository;
import com.tomato.tomato_backend.repository.RestaurantRepository;
import com.tomato.tomato_backend.repository.RiderRepository;
import com.tomato.tomato_backend.service.DispatchService;
import com.tomato.tomato_backend.service.RiderLocationService;

@Service
public class DispatchServiceImpl implements DispatchService {

    private static final Logger log = LoggerFactory.getLogger(DispatchServiceImpl.class);
    private static final int MAX_CANDIDATES = 500;
    private static final Duration NO_RIDER_RETRY = Duration.ofSeconds(3);
    /** A rider who let an offer expire is not asked again for this order during this time. */
    private static final Duration ASK_AGAIN_AFTER = Duration.ofMinutes(2);

    private final OrderRepository orders;
    private final OfferRepository offers;
    private final RiderRepository riders;
    private final RestaurantRepository restaurants;
    private final RiderLocationService locations;
    private final DispatchQueue queue;
    private final double radiusKm;
    private final Duration offerTimeout;

    public DispatchServiceImpl(OrderRepository orders, OfferRepository offers, RiderRepository riders,
            RestaurantRepository restaurants, RiderLocationService locations, DispatchQueue queue,
            @Value("${app.dispatch.radius-km}") double radiusKm,
            @Value("${app.dispatch.offer-timeout-seconds}") long offerTimeoutSeconds) {
        this.orders = orders;
        this.offers = offers;
        this.riders = riders;
        this.restaurants = restaurants;
        this.locations = locations;
        this.queue = queue;
        this.radiusKm = radiusKm;
        this.offerTimeout = Duration.ofSeconds(offerTimeoutSeconds);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void dispatch(Long orderId) {
        Order order = orders.findByIdForUpdate(orderId).orElse(null);
        if (order == null || order.getStatus() != OrderStatus.READY || order.getRiderId() != null) {
            return; // nothing to do
        }
        Instant now = Instant.now();
        List<Offer> history = offers.findByOrderId(orderId);
        for (Offer offer : history) {
            if (offer.isOpen(now)) {
                queue.add(orderId, Duration.between(now, offer.getExpiresAt())); // wait for the answer
                return;
            }
            if (offer.getStatus() == OfferStatus.PENDING) {
                offer.expire();
            }
        }

        Long riderId = pickRider(order, history, now);
        if (riderId == null) {
            queue.add(orderId, NO_RIDER_RETRY);
            return;
        }
        offers.save(new Offer(orderId, riderId, now.plus(offerTimeout)));
        queue.add(orderId, offerTimeout); // check again when the offer runs out
        log.info("Order {} offered to rider {}", orderId, riderId);
    }

    /** The nearest online rider who has room, counting offers they have not answered yet. */
    private Long pickRider(Order order, List<Offer> history, Instant now) {
        Restaurant restaurant = restaurants.findById(order.getRestaurantId()).orElseThrow();
        Set<Long> alreadyAsked = history.stream()
                .filter(o -> o.getCreatedAt().isAfter(now.minus(ASK_AGAIN_AFTER)))
                .map(Offer::getRiderId)
                .collect(Collectors.toSet());

        List<Long> nearby = locations
                .findNearest(restaurant.getLat(), restaurant.getLng(), radiusKm, MAX_CANDIDATES)
                .stream()
                .filter(id -> !alreadyAsked.contains(id))
                .toList();
        if (nearby.isEmpty()) {
            return null;
        }
        Map<Long, Rider> byId = riders.findAllById(nearby).stream()
                .collect(Collectors.toMap(Rider::getUserId, Function.identity()));
        Map<Long, Long> openOffers = offers.findRiderIdsOfOpenOffers(nearby, now).stream()
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));

        return nearby.stream()
                .filter(byId::containsKey)
                .filter(id -> byId.get(id).getActiveOrders() + openOffers.getOrDefault(id, 0L)
                        < byId.get(id).getCapacity())
                .findFirst()
                .orElse(null);
    }
}
