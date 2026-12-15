package com.example.shortlink.auth;

public record AuthInfo(Long tenantId, String apiKey, int qpsLimit) {
}
