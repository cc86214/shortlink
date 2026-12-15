package com.example.shortlink.vo;

import java.time.LocalDateTime;

public record CreateLinkVO(String shortCode, String shortUrl, LocalDateTime expireAt) {
}
