package com.example.shortlink.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public record CreateLinkRequest(

        @NotBlank(message = "longUrl 不能为空")
        @Size(max = 2048, message = "longUrl 长度不能超过 2048")
        String longUrl,

        @Pattern(regexp = "^[A-Za-z0-9]{6,12}$", message = "自定义短码需为 6-12 位字母或数字")
        String customCode,

        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        LocalDateTime expireAt,

        String requestId
) {
}
