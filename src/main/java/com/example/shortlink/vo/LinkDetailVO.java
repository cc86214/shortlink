package com.example.shortlink.vo;

import java.time.LocalDateTime;

public record LinkDetailVO(String shortCode, String longUrl, Integer status,
                           Long pv, LocalDateTime createdAt, LocalDateTime expireAt) {
}
