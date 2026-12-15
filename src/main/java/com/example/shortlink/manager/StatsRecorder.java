package com.example.shortlink.manager;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * 跳转访问统计：只写 Redis，由定时任务批量落库。
 */
@Component
@RequiredArgsConstructor
public class StatsRecorder {

    public static final String PENDING_KEY = "stats:pending";
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.BASIC_ISO_DATE;
    private static final Duration TTL = Duration.ofDays(2);

    private final StringRedisTemplate redisTemplate;

    public void record(String code, String ip) {
        String date = LocalDate.now().format(DATE_FORMAT);
        String hashKey = hashKey(code, date);
        redisTemplate.opsForHash().increment(hashKey, "pv", 1);
        redisTemplate.expire(hashKey, TTL);

        String uvKey = uvKey(code, date);
        redisTemplate.opsForHyperLogLog().add(uvKey, ip == null ? "unknown" : ip);
        redisTemplate.expire(uvKey, TTL);

        redisTemplate.opsForSet().add(PENDING_KEY, code + ":" + date);
    }

    public static String hashKey(String code, String date) {
        return "stats:" + code + ":" + date;
    }

    public static String uvKey(String code, String date) {
        return "uv:" + code + ":" + date;
    }
}
