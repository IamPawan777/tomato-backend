package com.tomato.tomato_backend.service.impl;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.IntStream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tomato.tomato_backend.dto.EvalActorsRequest;
import com.tomato.tomato_backend.dto.EvalActorsResponse;
import com.tomato.tomato_backend.dto.EvalActorsResponse.Actor;
import com.tomato.tomato_backend.dto.EvalActorsResponse.RiderActor;
import com.tomato.tomato_backend.entity.Restaurant;
import com.tomato.tomato_backend.entity.Rider;
import com.tomato.tomato_backend.entity.Role;
import com.tomato.tomato_backend.entity.User;
import com.tomato.tomato_backend.repository.RestaurantRepository;
import com.tomato.tomato_backend.repository.RiderRepository;
import com.tomato.tomato_backend.repository.UserRepository;
import com.tomato.tomato_backend.security.JwtService;
import com.tomato.tomato_backend.service.EvalService;

@Service
public class EvalServiceImpl implements EvalService {

    private static final int DEFAULT_RIDER_CAPACITY = 2;
    /** About 500 metres. */
    private static final double SPREAD_DEGREES = 0.005;

    private final UserRepository users;
    private final RiderRepository riders;
    private final RestaurantRepository restaurants;
    private final JwtService jwtService;

    public EvalServiceImpl(UserRepository users, RiderRepository riders, RestaurantRepository restaurants,
            JwtService jwtService) {
        this.users = users;
        this.riders = riders;
        this.restaurants = restaurants;
        this.jwtService = jwtService;
    }

    @Override
    @Transactional
    public EvalActorsResponse createActors(EvalActorsRequest request) {
        int capacity = request.riderCapacity() == null ? DEFAULT_RIDER_CAPACITY : request.riderCapacity();

        var newRiders = IntStream.range(0, request.riders()).mapToObj(i -> {
            User user = createUser(Role.RIDER);
            riders.save(new Rider(user.getId(), capacity));
            return new RiderActor(user.getId(), jwtService.createToken(user), capacity);
        }).toList();

        var newRestaurants = IntStream.range(0, request.restaurants()).mapToObj(i -> {
            User user = createUser(Role.RESTAURANT);
            restaurants.save(new Restaurant(user.getId(),
                    jitter(request.near().lat()), jitter(request.near().lng())));
            return new Actor(user.getId(), jwtService.createToken(user));
        }).toList();

        var newCustomers = IntStream.range(0, request.customers()).mapToObj(i -> {
            User user = createUser(Role.CUSTOMER);
            return new Actor(user.getId(), jwtService.createToken(user));
        }).toList();

        return new EvalActorsResponse(newRiders, newRestaurants, newCustomers);
    }

    private User createUser(Role role) {
        String key = UUID.randomUUID().toString();
        return users.save(new User("eval-" + role.name().toLowerCase(), key + "@eval.local", null, role));
    }

    private double jitter(double value) {
        return value + ThreadLocalRandom.current().nextDouble(-SPREAD_DEGREES, SPREAD_DEGREES);
    }
}
