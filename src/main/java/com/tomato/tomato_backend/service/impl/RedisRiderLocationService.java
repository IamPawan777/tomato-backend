package com.tomato.tomato_backend.service.impl;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.geo.Distance;
import org.springframework.data.geo.Metrics;
import org.springframework.data.geo.Point;
import org.springframework.data.redis.connection.RedisGeoCommands.GeoSearchCommandArgs;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.domain.geo.GeoReference;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.tomato.tomato_backend.dto.LocationResponse;
import com.tomato.tomato_backend.service.RiderLocationService;

/**
 * Two Redis keys: a GEO set with positions and a sorted set with the last ping time.
 * A ping never touches MySQL, so location writes stay cheap.
 */
@Service
public class RedisRiderLocationService implements RiderLocationService {

    private static final String POSITIONS = "riders:geo";
    private static final String LAST_SEEN = "riders:lastseen";

    private final StringRedisTemplate redis;
    private final Duration offlineAfter;

    public RedisRiderLocationService(StringRedisTemplate redis,
            @Value("${app.location.offline-after-seconds}") long offlineAfterSeconds) {
        this.redis = redis;
        this.offlineAfter = Duration.ofSeconds(offlineAfterSeconds);
    }

    @Override
    public void update(Long riderId, double lat, double lng) {
        String member = String.valueOf(riderId);
        redis.opsForGeo().add(POSITIONS, new Point(lng, lat), member); // Redis wants longitude first
        redis.opsForZSet().add(LAST_SEEN, member, Instant.now().toEpochMilli());
    }

    @Override
    public Optional<LocationResponse> find(Long riderId) {
        String member = String.valueOf(riderId);
        if (!isOnline(member)) {
            return Optional.empty();
        }
        List<Point> points = redis.opsForGeo().position(POSITIONS, member);
        if (points == null || points.isEmpty() || points.get(0) == null) {
            return Optional.empty();
        }
        return Optional.of(new LocationResponse(points.get(0).getY(), points.get(0).getX()));
    }

    @Override
    public List<Long> findNearest(double lat, double lng, double radiusKm, int limit) {
        var results = redis.opsForGeo().search(POSITIONS,
                GeoReference.fromCoordinate(lng, lat),
                new Distance(radiusKm, Metrics.KILOMETERS),
                GeoSearchCommandArgs.newGeoSearchArgs().sortAscending().limit(limit));
        if (results == null) {
            return List.of();
        }
        List<String> members = results.getContent().stream()
                .map(r -> r.getContent().getName())
                .toList();
        if (members.isEmpty()) {
            return List.of();
        }
        List<Double> lastSeen = redis.opsForZSet().score(LAST_SEEN, members.toArray());
        double cutoff = cutoff();
        return IntStream.range(0, members.size())
                .filter(i -> lastSeen.get(i) != null && lastSeen.get(i) > cutoff)
                .mapToObj(i -> Long.valueOf(members.get(i)))
                .toList();
    }

    @Override
    @Scheduled(fixedDelay = 5000)
    public void removeOfflineRiders() {
        Set<String> stale = redis.opsForZSet().rangeByScore(LAST_SEEN, 0, cutoff());
        if (stale == null || stale.isEmpty()) {
            return;
        }
        Object[] members = stale.toArray();
        redis.opsForZSet().remove(POSITIONS, members); // a GEO set is a sorted set underneath
        redis.opsForZSet().remove(LAST_SEEN, members);
    }

    private boolean isOnline(String member) {
        Double lastSeen = redis.opsForZSet().score(LAST_SEEN, member);
        return lastSeen != null && lastSeen > cutoff();
    }

    private double cutoff() {
        return Instant.now().minus(offlineAfter).toEpochMilli();
    }
}
