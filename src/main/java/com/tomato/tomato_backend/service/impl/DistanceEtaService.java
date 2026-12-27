package com.tomato.tomato_backend.service.impl;

import java.time.Duration;
import java.time.Instant;

import org.springframework.stereotype.Service;

import com.tomato.tomato_backend.dto.LocationResponse;
import com.tomato.tomato_backend.entity.Order;
import com.tomato.tomato_backend.entity.Restaurant;
import com.tomato.tomato_backend.service.EtaService;

/** A simple estimate: straight line distance, stretched for roads, at city speed. */
@Service
public class DistanceEtaService implements EtaService {

    private static final double SPEED_KMPH = 20;
    private static final double ROAD_FACTOR = 1.3;
    private static final int PREPARATION_SECONDS = 15 * 60;
    private static final int RIDER_SEARCH_SECONDS = 5 * 60;
    private static final int MINIMUM_SECONDS = 60;

    @Override
    public Integer etaSeconds(Order order, Restaurant restaurant, LocationResponse rider) {
        int restaurantToDrop = travel(restaurant.getLat(), restaurant.getLng(),
                order.getDropLat(), order.getDropLng());

        return switch (order.getStatus()) {
            case PLACED, ACCEPTED -> {
                long elapsed = Duration.between(order.getCreatedAt(), Instant.now()).toSeconds();
                int cooking = (int) Math.max(MINIMUM_SECONDS, PREPARATION_SECONDS - elapsed);
                yield cooking + restaurantToDrop;
            }
            case READY -> rider == null
                    ? RIDER_SEARCH_SECONDS + restaurantToDrop
                    : travel(rider.lat(), rider.lng(), restaurant.getLat(), restaurant.getLng()) + restaurantToDrop;
            case PICKED_UP -> Math.max(MINIMUM_SECONDS, rider == null
                    ? restaurantToDrop
                    : travel(rider.lat(), rider.lng(), order.getDropLat(), order.getDropLng()));
            case DELIVERED -> 0;
            case CANCELLED -> null;
        };
    }

    private int travel(double lat1, double lng1, double lat2, double lng2) {
        double km = distanceKm(lat1, lng1, lat2, lng2) * ROAD_FACTOR;
        return (int) Math.round(km / SPEED_KMPH * 3600);
    }

    /** Haversine formula. */
    private double distanceKm(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.pow(Math.sin(dLat / 2), 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.pow(Math.sin(dLng / 2), 2);
        return 2 * 6371 * Math.asin(Math.sqrt(a));
    }
}
