package com.example.shortlink.ratelimit;

import com.example.shortlink.common.BizException;
import com.example.shortlink.common.ErrorCode;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

@Component
@RequiredArgsConstructor
public class RateLimiter {

    private final StringRedisTemplate redisTemplate;
    private DefaultRedisScript<Long> script;

    @PostConstruct
    public void init() {
        script = new DefaultRedisScript<>();
        script.setLocation(new ClassPathResource("lua/rate_limit.lua"));
        script.setResultType(Long.class);
    }

    /**
     * 固定窗口限流，窗口 1 秒。
     *
     * @param dimension 维度，如 api、ip
     * @param id        维度标识，如 apiKey、IP
     * @param limit     每秒允许次数
     */
    public void check(String dimension, String id, int limit) {
        String key = "rl:" + dimension + ":" + id + ":" + Instant.now().getEpochSecond();
        Long count = redisTemplate.execute(script, List.of(key), "1");
        if (count != null && count > limit) {
            throw new BizException(ErrorCode.RATE_LIMIT);
        }
    }
}
