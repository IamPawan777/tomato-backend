package com.tomato.tomato_backend;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.tomato.tomato_backend.dto.CreateOrderRequest;
import com.tomato.tomato_backend.dto.EvalActorsRequest;
import com.tomato.tomato_backend.dto.PaymentWebhookEvent;
import com.tomato.tomato_backend.entity.Offer;
import com.tomato.tomato_backend.entity.OrderStatus;
import com.tomato.tomato_backend.entity.Role;
import com.tomato.tomato_backend.repository.OfferRepository;
import com.tomato.tomato_backend.repository.OrderRepository;
import com.tomato.tomato_backend.repository.RiderRepository;
import com.tomato.tomato_backend.security.CurrentUser;
import com.tomato.tomato_backend.service.EvalService;
import com.tomato.tomato_backend.service.OfferService;
import com.tomato.tomato_backend.service.OrderService;
import com.tomato.tomato_backend.service.PaymentService;

/** Many riders accept many offers at the same moment. Needs MySQL and Redis. */
@SpringBootTest
class DispatchRaceTest {

    @Autowired EvalService evalService;
    @Autowired OrderService orderService;
    @Autowired PaymentService paymentService;
    @Autowired OfferService offerService;
    @Autowired OfferRepository offers;
    @Autowired OrderRepository orders;
    @Autowired RiderRepository riders;

    @Test
    void neverTwoRidersPerOrderAndNeverOverCapacity() throws Exception {
        // 3 riders x capacity 2 = 6 slots, 10 orders, every rider is offered every order
        var actors = evalService.createActors(new EvalActorsRequest(3, 1, 1,
                new EvalActorsRequest.Point(28.61, 77.2), 2));
        Long restaurantId = actors.restaurants().get(0).id();
        Long customerId = actors.customers().get(0).id();
        var restaurant = new CurrentUser(restaurantId, Role.RESTAURANT);

        List<Long> orderIds = new ArrayList<>();
        List<Callable<Boolean>> accepts = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            Long orderId = orderService.create(customerId, UUID.randomUUID().toString(),
                    new CreateOrderRequest(restaurantId,
                            List.of(new CreateOrderRequest.Item("Dosa", 1, BigDecimal.TEN)), null))
                    .order().id();
            paymentService.handle(new PaymentWebhookEvent(UUID.randomUUID().toString(), "payment.succeeded",
                    new PaymentWebhookEvent.Data(orderId, BigDecimal.TEN)));
            orderService.updateStatus(orderId, OrderStatus.ACCEPTED, restaurant);
            orderService.updateStatus(orderId, OrderStatus.READY, restaurant);
            orderIds.add(orderId);

            for (var rider : actors.riders()) {
                Long offerId = offers.save(new Offer(orderId, rider.id(), Instant.now().plusSeconds(60))).getId();
                accepts.add(() -> {
                    try {
                        offerService.accept(rider.id(), offerId);
                        return true;
                    } catch (RuntimeException e) {
                        return false;
                    }
                });
            }
        }

        long accepted = 0;
        try (var pool = Executors.newFixedThreadPool(16)) {
            for (var result : pool.invokeAll(accepts)) {
                accepted += result.get() ? 1 : 0;
            }
        }

        var assigned = orders.findAllById(orderIds).stream()
                .filter(o -> o.getRiderId() != null)
                .collect(Collectors.groupingBy(o -> o.getRiderId(), Collectors.counting()));
        assertEquals(6, accepted, "one successful accept per free slot");
        assertEquals(6, assigned.values().stream().mapToLong(Long::longValue).sum());
        for (var rider : actors.riders()) {
            assertEquals(2, assigned.get(rider.id()));
            assertEquals(2, riders.findById(rider.id()).orElseThrow().getActiveOrders());
        }
    }
}
