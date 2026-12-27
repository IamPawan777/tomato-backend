package com.tomato.tomato_backend.service.impl;

import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tomato.tomato_backend.dto.AuthResponse;
import com.tomato.tomato_backend.dto.LoginRequest;
import com.tomato.tomato_backend.dto.RegisterRequest;
import com.tomato.tomato_backend.entity.Restaurant;
import com.tomato.tomato_backend.entity.Rider;
import com.tomato.tomato_backend.entity.Role;
import com.tomato.tomato_backend.entity.User;
import com.tomato.tomato_backend.exception.ApiException;
import com.tomato.tomato_backend.repository.RestaurantRepository;
import com.tomato.tomato_backend.repository.RiderRepository;
import com.tomato.tomato_backend.repository.UserRepository;
import com.tomato.tomato_backend.security.JwtService;
import com.tomato.tomato_backend.service.AuthService;

@Service
public class AuthServiceImpl implements AuthService {

    private static final int DEFAULT_RIDER_CAPACITY = 2;

    private final UserRepository users;
    private final RiderRepository riders;
    private final RestaurantRepository restaurants;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthServiceImpl(UserRepository users, RiderRepository riders, RestaurantRepository restaurants,
            PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.users = users;
        this.riders = riders;
        this.restaurants = restaurants;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Override
    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (request.role() == Role.ADMIN) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Admin accounts cannot be registered");
        }
        if (request.role() == Role.RESTAURANT && (request.lat() == null || request.lng() == null)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "A restaurant needs lat and lng");
        }
        String email = request.email().toLowerCase(Locale.ROOT);
        if (users.existsByEmail(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "EMAIL_TAKEN", "This email is already registered");
        }

        User user = users.save(new User(request.name(), email,
                passwordEncoder.encode(request.password()), request.role()));
        if (user.getRole() == Role.RIDER) {
            riders.save(new Rider(user.getId(), DEFAULT_RIDER_CAPACITY));
        }
        if (user.getRole() == Role.RESTAURANT) {
            restaurants.save(new Restaurant(user.getId(), request.lat(), request.lng()));
        }
        return toResponse(user);
    }

    @Override
    public AuthResponse login(LoginRequest request) {
        User user = users.findByEmail(request.email().toLowerCase(Locale.ROOT))
                .filter(u -> u.getPasswordHash() != null
                        && passwordEncoder.matches(request.password(), u.getPasswordHash()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "BAD_CREDENTIALS",
                        "Email or password is wrong"));
        return toResponse(user);
    }

    private AuthResponse toResponse(User user) {
        return new AuthResponse(user.getId(), user.getRole(), jwtService.createToken(user));
    }
}
