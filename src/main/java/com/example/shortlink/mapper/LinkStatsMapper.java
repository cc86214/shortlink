package com.example.shortlink.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.shortlink.entity.LinkStats;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;

public interface LinkStatsMapper extends BaseMapper<LinkStats> {

    @Insert("""
            INSERT INTO t_link_stats (short_code, stat_date, pv, uv)
            VALUES (#{shortCode}, #{statDate}, #{pv}, #{uv})
            ON DUPLICATE KEY UPDATE pv = VALUES(pv), uv = VALUES(uv)
            """)
    int upsert(@Param("shortCode") String shortCode,
               @Param("statDate") LocalDate statDate,
               @Param("pv") long pv,
               @Param("uv") long uv);

    @Select("SELECT COALESCE(SUM(pv), 0) FROM t_link_stats WHERE short_code = #{shortCode}")
    long sumPv(@Param("shortCode") String shortCode);
}
