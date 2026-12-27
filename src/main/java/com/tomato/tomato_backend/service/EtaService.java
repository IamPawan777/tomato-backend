package com.tomato.tomato_backend.service;

import com.tomato.tomato_backend.dto.LocationResponse;
import com.tomato.tomato_backend.entity.Order;
import com.tomato.tomato_backend.entity.Restaurant;

public interface EtaService {

    /** Seconds until delivery; null for a cancelled order. rider may be null. */
    Integer etaSeconds(Order order, Restaurant restaurant, LocationResponse rider);
}
