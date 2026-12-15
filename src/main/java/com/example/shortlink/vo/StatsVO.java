package com.example.shortlink.vo;

import java.util.List;

public record StatsVO(String shortCode, long totalPv, long totalUv, List<DailyStatsVO> daily) {
}
