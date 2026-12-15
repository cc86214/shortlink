package com.example.shortlink.task;

import com.example.shortlink.manager.StatsRecorder;
import com.example.shortlink.mapper.LinkStatsMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Set;

/**
 * 每分钟把 Redis 中的访问计数批量写入 MySQL。
 * 简化实现，允许极端并发下丢失少量计数。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StatsFlushTask {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.BASIC_ISO_DATE;

    private final StringRedisTemplate redisTemplate;
    private final LinkStatsMapper linkStatsMapper;

    @Scheduled(fixedDelay = 60_000)
    public void flush() {
        Set<String> pending = redisTemplate.opsForSet().members(StatsRecorder.PENDING_KEY);
        if (pending == null || pending.isEmpty()) {
            return;
        }
        for (String item : pending) {
            try {
                flushItem(item);
                redisTemplate.opsForSet().remove(StatsRecorder.PENDING_KEY, item);
            } catch (Exception e) {
                log.warn("flush stats failed, item={}", item, e);
            }
        }
    }

    private void flushItem(String item) {
        int index = item.lastIndexOf(':');
        if (index <= 0) {
            return;
        }
        String code = item.substring(0, index);
        String date = item.substring(index + 1);

        String hashKey = StatsRecorder.hashKey(code, date);
        String uvKey = StatsRecorder.uvKey(code, date);

        Object pvValue = redisTemplate.opsForHash().get(hashKey, "pv");
        long pv = pvValue == null ? 0 : Long.parseLong(pvValue.toString());
        Long uv = redisTemplate.opsForHyperLogLog().size(uvKey);
        if (pv == 0 && (uv == null || uv == 0)) {
            redisTemplate.delete(hashKey);
            redisTemplate.delete(uvKey);
            return;
        }

        LocalDate statDate = LocalDate.parse(date, DATE_FORMAT);
        linkStatsMapper.upsert(code, statDate, pv, uv == null ? 0 : uv);

        redisTemplate.delete(hashKey);
        redisTemplate.delete(uvKey);
    }
}
