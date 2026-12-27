package com.tomato.tomato_backend.service;

import java.util.List;
import java.util.Optional;

import com.tomato.tomato_backend.dto.LocationResponse;

/** Where the riders are right now. A rider with no recent ping is offline. */
public interface RiderLocationService {

    void update(Long riderId, double lat, double lng);

    /** Empty when the rider is offline. */
    Optional<LocationResponse> find(Long riderId);

    /** Online riders within the radius, nearest first. */
    List<Long> findNearest(double lat, double lng, double radiusKm, int limit);

    void removeOfflineRiders();
}
