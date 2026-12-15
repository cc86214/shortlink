package com.example.shortlink.manager;

import com.example.shortlink.common.BizException;
import com.example.shortlink.common.ErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Redis 号段发号器：一次取一批 ID，本地分配，减少 Redis 往返。
 */
@Component
public class SegmentIdGenerator {

    private static final String SEGMENT_KEY = "shortlink:segment";

    private final StringRedisTemplate redisTemplate;
    private final long step;
    private final AtomicLong current = new AtomicLong(0);
    private final AtomicLong max = new AtomicLong(0);

    public SegmentIdGenerator(StringRedisTemplate redisTemplate,
                              @Value("${shortlink.segment.step:1000}") long step) {
        this.redisTemplate = redisTemplate;
        this.step = step;
    }

    public long nextId() {
        while (true) {
            long cur = current.get();
            if (cur < max.get()) {
                if (current.compareAndSet(cur, cur + 1)) {
                    return cur + 1;
                }
                continue;
            }
            synchronized (this) {
                if (current.get() < max.get()) {
                    continue;
                }
                Long end = redisTemplate.opsForValue().increment(SEGMENT_KEY, step);
                if (end == null) {
                    throw new BizException(ErrorCode.SYSTEM_ERROR, "号段获取失败");
                }
                current.set(end - step);
                max.set(end);
            }
        }
    }
}
