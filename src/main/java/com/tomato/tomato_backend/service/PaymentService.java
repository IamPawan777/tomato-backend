package com.tomato.tomato_backend.service;

import com.tomato.tomato_backend.dto.PaymentWebhookEvent;

public interface PaymentService {

    /** Returns "processed", "duplicate" or "ignored". */
    String handle(PaymentWebhookEvent event);
}
