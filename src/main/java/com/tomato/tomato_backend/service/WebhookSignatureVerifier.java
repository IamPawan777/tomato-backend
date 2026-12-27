package com.tomato.tomato_backend.service;

public interface WebhookSignatureVerifier {

    /** Throws 401 when the signature is missing, wrong or too old. */
    void verify(String signatureHeader, byte[] rawBody);
}
