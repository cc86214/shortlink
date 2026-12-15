package com.example.shortlink.service;

import com.example.shortlink.vo.StatsVO;

import java.time.LocalDate;

public interface StatsService {

    StatsVO query(String code, LocalDate from, LocalDate to, Long tenantId);
}
