package com.tomato.tomato_backend.controller;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.tomato.tomato_backend.dto.LocationRequest;
import com.tomato.tomato_backend.dto.LocationResponse;
import com.tomato.tomato_backend.exception.ApiException;
import com.tomato.tomato_backend.security.CurrentUser;
import com.tomato.tomato_backend.service.RiderLocationService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/riders/{id}")
public class RiderController {

    private final RiderLocationService locations;

    public RiderController(RiderLocationService locations) {
        this.locations = locations;
    }

    @PostMapping("/location")
    @PreAuthorize("hasRole('RIDER')")
    public Map<String, String> updateLocation(@PathVariable Long id, @Valid @RequestBody LocationRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        requireSelf(id, jwt);
        locations.update(id, request.lat(), request.lng());
        return Map.of("status", "online");
    }

    @GetMapping("/location")
    @PreAuthorize("hasAnyRole('RIDER', 'ADMIN')")
    public LocationResponse location(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        if (!jwt.getClaimAsString("role").equals("ADMIN")) {
            requireSelf(id, jwt);
        }
        return locations.find(id).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "RIDER_OFFLINE", "Rider is offline"));
    }

    private void requireSelf(Long riderId, Jwt jwt) {
        if (!CurrentUser.from(jwt).id().equals(riderId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "You can only use your own rider id");
        }
    }
}
