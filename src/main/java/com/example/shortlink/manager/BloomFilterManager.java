package com.example.shortlink.manager;

import org.redisson.api.RBloomFilter;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class BloomFilterManager {

    private static final String FILTER_NAME = "shortlink:bloom";

    private final RBloomFilter<String> bloomFilter;

    public BloomFilterManager(RedissonClient redissonClient,
                              @Value("${shortlink.bloom.expected-insertions:1000000}") long expectedInsertions,
                              @Value("${shortlink.bloom.false-probability:0.01}") double falseProbability) {
        this.bloomFilter = redissonClient.getBloomFilter(FILTER_NAME);
        this.bloomFilter.tryInit(expectedInsertions, falseProbability);
    }

    public void add(String code) {
        bloomFilter.add(code);
    }

    public boolean mightContain(String code) {
        return bloomFilter.contains(code);
    }
}
