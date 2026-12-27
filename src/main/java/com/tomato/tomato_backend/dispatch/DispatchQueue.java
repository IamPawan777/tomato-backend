package com.tomato.tomato_backend.dispatch;

import java.time.Duration;
import java.util.List;

/** Orders waiting for the dispatch worker. Each entry becomes due after a delay. */
public interface DispatchQueue {

    void add(Long orderId, Duration delay);

    /** Adds only if the order is not already queued. */
    void addIfMissing(Long orderId);

    /** Removes and returns the orders that are due now. */
    List<Long> takeDue(int max);
}
