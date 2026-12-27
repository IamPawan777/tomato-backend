package com.tomato.tomato_backend.dispatch;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/** A sorted set: member = order id, score = the time it becomes due. */
@Component
public class RedisDispatchQueue implements DispatchQueue {

    private static final String KEY = "dispatch:queue";

    private final StringRedisTemplate redis;

    public RedisDispatchQueue(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public void add(Long orderId, Duration delay) {
        redis.opsForZSet().add(KEY, String.valueOf(orderId), Instant.now().plus(delay).toEpochMilli());
    }

    @Override
    public void addIfMissing(Long orderId) {
        redis.opsForZSet().addIfAbsent(KEY, String.valueOf(orderId), Instant.now().toEpochMilli());
    }

    @Override
    public List<Long> takeDue(int max) {
        Set<String> due = redis.opsForZSet().rangeByScore(KEY, 0, Instant.now().toEpochMilli(), 0, max);
        if (due == null) {
            return List.of();
        }
        // only the worker whose remove succeeds owns the entry
        return due.stream()
                .filter(id -> Long.valueOf(1).equals(redis.opsForZSet().remove(KEY, id)))
                .map(Long::valueOf)
                .toList();
    }
}
