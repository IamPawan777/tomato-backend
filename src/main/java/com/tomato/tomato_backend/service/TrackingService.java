package com.tomato.tomato_backend.service;

import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.tomato.tomato_backend.dto.TrackingUpdate;
import com.tomato.tomato_backend.security.CurrentUser;

public interface TrackingService {

    /** The order's state right now. */
    TrackingUpdate snapshot(Long orderId);

    /** Opens a live stream; only for people who may see the order. */
    SseEmitter subscribe(Long orderId, CurrentUser user);
}
