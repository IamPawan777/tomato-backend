package com.tomato.tomato_backend.service.impl;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.tomato.tomato_backend.exception.ApiException;
import com.tomato.tomato_backend.service.WebhookSignatureVerifier;

/** Header: t=<unix seconds>,v1=<hex HMAC-SHA256(secret, "<t>.<raw body>")> */
@Service
public class HmacSignatureVerifier implements WebhookSignatureVerifier {

    private static final Pattern HEADER = Pattern.compile("t=(\\d{1,12}),v1=([0-9a-fA-F]{64})");
    /** Older (or future) timestamps are rejected, so a captured request cannot be replayed later. */
    private static final long TOLERANCE_SECONDS = 300;

    private final SecretKeySpec key;

    public HmacSignatureVerifier(@Value("${app.payment.webhook-secret}") String secret) {
        this.key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    @Override
    public void verify(String signatureHeader, byte[] rawBody) {
        Matcher m = HEADER.matcher(signatureHeader == null ? "" : signatureHeader.trim());
        if (!m.matches()) {
            throw invalid("Signature header is missing or malformed");
        }
        String timestamp = m.group(1);
        if (Math.abs(Instant.now().getEpochSecond() - Long.parseLong(timestamp)) > TOLERANCE_SECONDS) {
            throw invalid("Signature timestamp is outside the allowed window");
        }
        byte[] expected = hmac(timestamp, rawBody);
        // constant-time comparison
        if (!MessageDigest.isEqual(expected, HexFormat.of().parseHex(m.group(2)))) {
            throw invalid("Signature does not match");
        }
    }

    private byte[] hmac(String timestamp, byte[] rawBody) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(key);
            mac.update((timestamp + ".").getBytes(StandardCharsets.UTF_8));
            return mac.doFinal(rawBody);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private ApiException invalid(String message) {
        return new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_SIGNATURE", message);
    }
}
