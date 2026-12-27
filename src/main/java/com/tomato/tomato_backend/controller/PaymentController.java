package com.tomato.tomato_backend.controller;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.tomato.tomato_backend.dto.PaymentWebhookEvent;
import com.tomato.tomato_backend.exception.ApiException;
import com.tomato.tomato_backend.service.PaymentService;
import com.tomato.tomato_backend.service.WebhookSignatureVerifier;

import jakarta.validation.Validator;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** No JWT here: the caller proves who it is with the HMAC signature. */
@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final WebhookSignatureVerifier verifier;
    private final PaymentService paymentService;
    private final JsonMapper jsonMapper;
    private final Validator validator;

    public PaymentController(WebhookSignatureVerifier verifier, PaymentService paymentService,
            JsonMapper jsonMapper, Validator validator) {
        this.verifier = verifier;
        this.paymentService = paymentService;
        this.jsonMapper = jsonMapper;
        this.validator = validator;
    }

    /** The body is taken as raw bytes because the signature covers exactly those bytes. */
    @PostMapping("/webhook")
    public Map<String, String> webhook(
            @RequestHeader(name = "X-Signature", required = false) String signature,
            @RequestBody byte[] rawBody) {
        verifier.verify(signature, rawBody);
        return Map.of("status", paymentService.handle(parse(rawBody)));
    }

    private PaymentWebhookEvent parse(byte[] rawBody) {
        try {
            PaymentWebhookEvent event = jsonMapper.readValue(rawBody, PaymentWebhookEvent.class);
            if (event != null && validator.validate(event).isEmpty()) {
                return event;
            }
        } catch (JacksonException e) {
            // handled below
        }
        throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Webhook body is not valid");
    }
}
