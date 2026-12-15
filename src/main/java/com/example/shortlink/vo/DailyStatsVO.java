package com.example.shortlink.vo;

import java.time.LocalDate;

public record DailyStatsVO(LocalDate date, long pv, long uv) {
}
