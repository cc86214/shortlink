package com.example.shortlink.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;

@Data
@TableName("t_link_stats")
public class LinkStats {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String shortCode;
    private LocalDate statDate;
    private Long pv;
    private Long uv;
}
