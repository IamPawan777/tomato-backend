package com.tomato.tomato_backend.service.impl;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.tomato.tomato_backend.dto.LocationResponse;
import com.tomato.tomato_backend.dto.TrackingUpdate;
import com.tomato.tomato_backend.entity.Order;
import com.tomato.tomato_backend.entity.OrderStatus;
import com.tomato.tomato_backend.entity.Restaurant;
import com.tomato.tomato_backend.event.OrderChangedEvent;
import com.tomato.tomato_backend.exception.ApiException;
import com.tomato.tomato_backend.repository.OrderRepository;
import com.tomato.tomato_backend.repository.RestaurantRepository;
import com.tomato.tomato_backend.security.CurrentUser;
import com.tomato.tomato_backend.service.EtaService;
import com.tomato.tomato_backend.service.OrderService;
import com.tomato.tomato_backend.service.RiderLocationService;
import com.tomato.tomato_backend.service.TrackingService;

/**
 * Server-Sent Events. Status changes are pushed at once; rider position and ETA every 2 seconds.
 * The open connections are kept in memory, so this works for a single app instance.
 */
@Service
public class SseTrackingService implements TrackingService {

    private static final long STREAM_TIMEOUT = Duration.ofMinutes(30).toMillis();

    private final Map<Long, List<SseEmitter>> subscribers = new ConcurrentHashMap<>();

    private final OrderRepository orders;
    private final RestaurantRepository restaurants;
    private final OrderService orderService;
    private final RiderLocationService locations;
    private final EtaService etaService;

    public SseTrackingService(OrderRepository orders, RestaurantRepository restaurants,
            OrderService orderService, RiderLocationService locations, EtaService etaService) {
        this.orders = orders;
        this.restaurants = restaurants;
        this.orderService = orderService;
        this.locations = locations;
        this.etaService = etaService;
    }

    @Override
    public TrackingUpdate snapshot(Long orderId) {
        Order order = orders.findById(orderId).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Order does not exist"));
        Restaurant restaurant = restaurants.findById(order.getRestaurantId()).orElseThrow();
        boolean active = order.getStatus() != OrderStatus.DELIVERED && order.getStatus() != OrderStatus.CANCELLED;
        LocationResponse rider = active && order.getRiderId() != null
                ? locations.find(order.getRiderId()).orElse(null)
                : null;
        return new TrackingUpdate(order.getId(), order.getStatus(), order.getRiderId(), rider,
                etaService.etaSeconds(order, restaurant, rider), Instant.now());
    }

    @Override
    public SseEmitter subscribe(Long orderId, CurrentUser user) {
        orderService.get(orderId, user); // throws 404 / 403

        SseEmitter emitter = new SseEmitter(STREAM_TIMEOUT);
        emitter.onCompletion(() -> remove(orderId, emitter));
        emitter.onTimeout(() -> remove(orderId, emitter));
        emitter.onError(e -> remove(orderId, emitter));
        subscribers.computeIfAbsent(orderId, id -> new CopyOnWriteArrayList<>()).add(emitter);

        send(orderId, emitter, "status", snapshot(orderId));
        return emitter;
    }

    @TransactionalEventListener
    public void onOrderChanged(OrderChangedEvent event) {
        publish(event.orderId(), "status");
    }

    @Scheduled(fixedDelay = 2000)
    public void pushPositions() {
        subscribers.keySet().forEach(orderId -> publish(orderId, "location"));
    }

    private void publish(Long orderId, String eventName) {
        List<SseEmitter> emitters = subscribers.get(orderId);
        if (emitters == null) {
            return;
        }
        TrackingUpdate update = snapshot(orderId);
        emitters.forEach(emitter -> send(orderId, emitter, eventName, update));
    }

    private void send(Long orderId, SseEmitter emitter, String eventName, TrackingUpdate update) {
        try {
            emitter.send(SseEmitter.event().name(eventName).data(update, MediaType.APPLICATION_JSON));
            if (update.status() == OrderStatus.DELIVERED || update.status() == OrderStatus.CANCELLED) {
                emitter.complete(); // nothing more will happen
                remove(orderId, emitter);
            }
        } catch (IOException | IllegalStateException e) {
            remove(orderId, emitter); // the client went away
        }
    }

    private void remove(Long orderId, SseEmitter emitter) {
        subscribers.computeIfPresent(orderId, (id, list) -> {
            list.remove(emitter);
            return list.isEmpty() ? null : list;
        });
    }
}
