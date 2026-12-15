package com.example.shortlink.vo;

import java.time.LocalDateTime;

public record LinkItemVO(String shortCode, String longUrl, Integer status,
                         LocalDateTime createdAt, LocalDateTime expireAt) {
}
