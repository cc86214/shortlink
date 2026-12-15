package com.example.shortlink.auth;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HmacUtilsTest {

    @Test
    void signIsDeterministic() {
        byte[] body = "{\"longUrl\":\"https://example.com\"}".getBytes(StandardCharsets.UTF_8);
        String first = HmacUtils.sign("secret", "POST", "/api/v1/links", "1765000000", "nonce1", body);
        String second = HmacUtils.sign("secret", "POST", "/api/v1/links", "1765000000", "nonce1", body);
        assertTrue(HmacUtils.equals(first, second));
    }

    @Test
    void bodyChangeBreaksSignature() {
        String first = HmacUtils.sign("secret", "POST", "/api/v1/links", "1765000000", "nonce1",
                "a".getBytes(StandardCharsets.UTF_8));
        String second = HmacUtils.sign("secret", "POST", "/api/v1/links", "1765000000", "nonce1",
                "b".getBytes(StandardCharsets.UTF_8));
        assertFalse(HmacUtils.equals(first, second));
    }
}
