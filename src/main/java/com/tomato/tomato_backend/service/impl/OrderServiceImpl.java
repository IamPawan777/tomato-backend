package com.tomato.tomato_backend.service.impl;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;
import java.util.Optional;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.tomato.tomato_backend.dto.CreateOrderRequest;
import com.tomato.tomato_backend.dto.OrderResponse;
import com.tomato.tomato_backend.entity.Order;
import com.tomato.tomato_backend.entity.OrderItem;
import com.tomato.tomato_backend.entity.OrderStatus;
import com.tomato.tomato_backend.entity.Restaurant;
import com.tomato.tomato_backend.entity.Role;
import com.tomato.tomato_backend.event.OrderChangedEvent;
import com.tomato.tomato_backend.exception.ApiException;
import com.tomato.tomato_backend.repository.OrderRepository;
import com.tomato.tomato_backend.repository.RestaurantRepository;
import com.tomato.tomato_backend.repository.RiderRepository;
import com.tomato.tomato_backend.security.CurrentUser;
import com.tomato.tomato_backend.service.OrderService;

@Service
public class OrderServiceImpl implements OrderService {

    private final OrderRepository orders;
    private final RestaurantRepository restaurants;
    private final RiderRepository riders;

    private final ApplicationEventPublisher publisher;

    public OrderServiceImpl(OrderRepository orders, RestaurantRepository restaurants, RiderRepository riders,
            ApplicationEventPublisher publisher) {
        this.publisher = publisher;
        this.orders = orders;
        this.restaurants = restaurants;
        this.riders = riders;
    }

    /**
     * Not @Transactional on purpose: if two requests with the same key arrive together,
     * the unique constraint rejects one, and it can then read the order the other saved.
     */
    @Override
    public CreateResult create(Long customerId, String idempotencyKey, CreateOrderRequest request) {
        if (idempotencyKey == null || idempotencyKey.isBlank() || idempotencyKey.length() > 100) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "IDEMPOTENCY_KEY_REQUIRED",
                    "Send an Idempotency-Key header (max 100 characters)");
        }
        String hash = sha256(request.toString());

        Optional<Order> existing = orders.findByCustomerIdAndIdempotencyKey(customerId, idempotencyKey);
        if (existing.isPresent()) {
            return replay(existing.get(), hash);
        }

        Restaurant restaurant = restaurants.findById(request.restaurantId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "RESTAURANT_NOT_FOUND",
                        "Restaurant does not exist"));
        double dropLat = request.drop() == null ? restaurant.getLat() : request.drop().lat();
        double dropLng = request.drop() == null ? restaurant.getLng() : request.drop().lng();
        var items = request.items().stream()
                .map(i -> new OrderItem(i.name(), i.quantity(), i.price()))
                .toList();

        try {
            Order saved = orders.save(new Order(customerId, restaurant.getUserId(), items,
                    dropLat, dropLng, idempotencyKey, hash));
            return new CreateResult(OrderResponse.from(saved), true);
        } catch (DataIntegrityViolationException e) {
            Order winner = orders.findByCustomerIdAndIdempotencyKey(customerId, idempotencyKey)
                    .orElseThrow(() -> e);
            return replay(winner, hash);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public OrderResponse get(Long orderId, CurrentUser user) {
        Order order = orders.findById(orderId).orElseThrow(this::notFound);
        checkAccess(order, user);
        return OrderResponse.from(order);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public OrderResponse updateStatus(Long orderId, OrderStatus next, CurrentUser user) {
        Order order = orders.findByIdForUpdate(orderId).orElseThrow(this::notFound);
        checkAccess(order, user);
        checkRoleMayDo(order.getStatus(), next, user.role());

        if (!order.getStatus().canMoveTo(next)) {
            throw new ApiException(HttpStatus.CONFLICT, "ILLEGAL_TRANSITION",
                    "Cannot move from " + order.getStatus() + " to " + next);
        }
        if (next == OrderStatus.ACCEPTED && !order.isPaid()) {
            throw new ApiException(HttpStatus.CONFLICT, "PAYMENT_REQUIRED", "The order is not paid yet");
        }

        order.changeStatus(next);
        boolean finished = next == OrderStatus.DELIVERED || next == OrderStatus.CANCELLED;
        if (finished && order.getRiderId() != null) {
            riders.releaseSlot(order.getRiderId());
        }
        publisher.publishEvent(new OrderChangedEvent(order.getId(), next));
        return OrderResponse.from(order);
    }

    /** Only the people on this order (and admin) may see or change it. */
    private void checkAccess(Order order, CurrentUser user) {
        boolean allowed = switch (user.role()) {
            case ADMIN -> true;
            case CUSTOMER -> Objects.equals(order.getCustomerId(), user.id());
            case RESTAURANT -> Objects.equals(order.getRestaurantId(), user.id());
            case RIDER -> Objects.equals(order.getRiderId(), user.id());
        };
        if (!allowed) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "This is not your order");
        }
    }

    /**
     * Restaurant: ACCEPTED, READY, and cancel before READY. Rider: PICKED_UP, DELIVERED.
     * Customer: cancel only while PLACED. Admin: any legal move.
     */
    private void checkRoleMayDo(OrderStatus current, OrderStatus next, Role role) {
        boolean allowed = switch (role) {
            case ADMIN -> true;
            case RESTAURANT -> next == OrderStatus.ACCEPTED || next == OrderStatus.READY
                    || (next == OrderStatus.CANCELLED && current != OrderStatus.READY);
            case RIDER -> next == OrderStatus.PICKED_UP || next == OrderStatus.DELIVERED;
            case CUSTOMER -> next == OrderStatus.CANCELLED && current == OrderStatus.PLACED;
        };
        if (!allowed) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN",
                    "A " + role + " cannot move an order from " + current + " to " + next);
        }
    }

    private CreateResult replay(Order order, String hash) {
        if (!order.getRequestHash().equals(hash)) {
            throw new ApiException(HttpStatus.CONFLICT, "IDEMPOTENCY_KEY_REUSED",
                    "This Idempotency-Key was used with a different request");
        }
        return new CreateResult(OrderResponse.from(order), false);
    }

    private ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Order does not exist");
    }

    private static String sha256(String text) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
