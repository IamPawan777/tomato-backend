package com.tomato.tomato_backend;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.tomato.tomato_backend.dto.LocationResponse;
import com.tomato.tomato_backend.entity.Order;
import com.tomato.tomato_backend.entity.OrderItem;
import com.tomato.tomato_backend.entity.OrderStatus;
import com.tomato.tomato_backend.entity.Restaurant;
import com.tomato.tomato_backend.service.impl.DistanceEtaService;

class EtaServiceTest {

    @Test
    void etaShrinksAsTheRiderGetsCloser() {
        var eta = new DistanceEtaService();
        var restaurant = new Restaurant(1L, 12.97, 77.59);
        var order = new Order(2L, 1L, List.of(new OrderItem("Dosa", 1, BigDecimal.TEN)),
                13.00, 77.59, "key", "hash");
        order.changeStatus(OrderStatus.PICKED_UP);

        int far = eta.etaSeconds(order, restaurant, new LocationResponse(12.97, 77.59));
        int near = eta.etaSeconds(order, restaurant, new LocationResponse(12.99, 77.59));

        assertTrue(near < far);
        assertTrue(far > 600 && far < 1200, "about 3.3 km at city speed, got " + far);
    }
}
