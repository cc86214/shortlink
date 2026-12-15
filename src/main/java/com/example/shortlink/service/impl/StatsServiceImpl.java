package com.example.shortlink.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.shortlink.common.BizException;
import com.example.shortlink.common.ErrorCode;
import com.example.shortlink.entity.LinkStats;
import com.example.shortlink.mapper.LinkStatsMapper;
import com.example.shortlink.service.LinkService;
import com.example.shortlink.service.StatsService;
import com.example.shortlink.vo.DailyStatsVO;
import com.example.shortlink.vo.StatsVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
@RequiredArgsConstructor
public class StatsServiceImpl implements StatsService {

    private static final int MAX_RANGE_DAYS = 90;

    private final LinkService linkService;
    private final LinkStatsMapper linkStatsMapper;

    @Override
    public StatsVO query(String code, LocalDate from, LocalDate to, Long tenantId) {
        linkService.assertOwnership(code, tenantId);

        LocalDate end = to == null ? LocalDate.now() : to;
        LocalDate start = from == null ? end.minusDays(6) : from;
        if (start.isAfter(end)) {
            throw new BizException(ErrorCode.PARAM_ERROR, "开始日期不能晚于结束日期");
        }
        if (ChronoUnit.DAYS.between(start, end) > MAX_RANGE_DAYS) {
            throw new BizException(ErrorCode.PARAM_ERROR, "查询范围不能超过 90 天");
        }

        List<LinkStats> list = linkStatsMapper.selectList(Wrappers.<LinkStats>lambdaQuery()
                .eq(LinkStats::getShortCode, code)
                .between(LinkStats::getStatDate, start, end)
                .orderByAsc(LinkStats::getStatDate));

        long totalPv = 0;
        long totalUv = 0;
        List<DailyStatsVO> daily = new java.util.ArrayList<>(list.size());
        for (LinkStats item : list) {
            long pv = item.getPv() == null ? 0 : item.getPv();
            long uv = item.getUv() == null ? 0 : item.getUv();
            totalPv += pv;
            totalUv += uv;
            daily.add(new DailyStatsVO(item.getStatDate(), pv, uv));
        }
        return new StatsVO(code, totalPv, totalUv, daily);
    }
}
