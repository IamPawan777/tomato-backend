package com.tomato.tomato_backend.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.tomato.tomato_backend.dto.CreateOrderRequest;
import com.tomato.tomato_backend.dto.OrderResponse;
import com.tomato.tomato_backend.dto.UpdateStatusRequest;
import com.tomato.tomato_backend.security.CurrentUser;
import com.tomato.tomato_backend.service.OrderService;
import com.tomato.tomato_backend.service.TrackingService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    private final TrackingService trackingService;

    public OrderController(OrderService orderService, TrackingService trackingService) {
        this.trackingService = trackingService;
        this.orderService = orderService;
    }

    /** 201 for a new order, 200 when the Idempotency-Key was already used. */
    @PostMapping
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<OrderResponse> create(
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody CreateOrderRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        var result = orderService.create(CurrentUser.from(jwt).id(), idempotencyKey, request);
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK).body(result.order());
    }

    @GetMapping("/{id}")
    public OrderResponse get(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return orderService.get(id, CurrentUser.from(jwt));
    }

    /** Live status, rider location and ETA as Server-Sent Events. */
    @GetMapping(path = "/{id}/track", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter track(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return trackingService.subscribe(id, CurrentUser.from(jwt));
    }

    @PostMapping("/{id}/status")
    public OrderResponse updateStatus(@PathVariable Long id, @Valid @RequestBody UpdateStatusRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return orderService.updateStatus(id, request.status(), CurrentUser.from(jwt));
    }
}
