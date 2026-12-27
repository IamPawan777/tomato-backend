package com.tomato.tomato_backend;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HexFormat;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.Test;

import com.tomato.tomato_backend.exception.ApiException;
import com.tomato.tomato_backend.service.impl.HmacSignatureVerifier;

class HmacSignatureVerifierTest {

    private static final String SECRET = "test-secret";
    private final HmacSignatureVerifier verifier = new HmacSignatureVerifier(SECRET);
    private final byte[] body = "{\"id\":\"evt_1\"}".getBytes(StandardCharsets.UTF_8);

    @Test
    void acceptsACorrectSignature() throws Exception {
        String header = sign(Instant.now().getEpochSecond(), body);
        assertDoesNotThrow(() -> verifier.verify(header, body));
    }

    @Test
    void rejectsForgedChangedAndOldRequests() throws Exception {
        long now = Instant.now().getEpochSecond();
        assertThrows(ApiException.class, () -> verifier.verify(null, body));
        assertThrows(ApiException.class, () -> verifier.verify("t=" + now + ",v1=" + "0".repeat(64), body));
        String header = sign(now, body);
        assertThrows(ApiException.class, () -> verifier.verify(header, "{}".getBytes()));
        String old = sign(now - 3600, body);
        assertThrows(ApiException.class, () -> verifier.verify(old, body));
    }

    private String sign(long t, byte[] payload) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        mac.update((t + ".").getBytes(StandardCharsets.UTF_8));
        return "t=" + t + ",v1=" + HexFormat.of().formatHex(mac.doFinal(payload));
    }
}
