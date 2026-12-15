package com.example.shortlink.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_api_key")
public class ApiKeyEntity {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String apiKey;
    private String apiSecret;
    private Long tenantId;
    private Integer qpsLimit;
    private Integer status;
    private LocalDateTime createdAt;
}
