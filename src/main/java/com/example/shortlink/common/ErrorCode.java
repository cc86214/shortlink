package com.example.shortlink.common;

import lombok.Getter;

@Getter
public enum ErrorCode {

    OK(0, 200, "ok"),
    PARAM_ERROR(40001, 400, "参数缺失或格式错误"),
    SIGN_ERROR(40101, 401, "签名校验失败"),
    API_KEY_INVALID(40102, 401, "API Key 无效或已禁用"),
    FORBIDDEN(40301, 403, "无权操作该短链"),
    NOT_FOUND(40401, 404, "短码不存在"),
    CODE_CONFLICT(40901, 409, "自定义短码已被占用"),
    GONE(41001, 410, "短链已过期或已失效"),
    RATE_LIMIT(42901, 429, "触发限流或超出配额"),
    SYSTEM_ERROR(50000, 500, "系统内部错误");

    private final int code;
    private final int httpStatus;
    private final String message;

    ErrorCode(int code, int httpStatus, String message) {
        this.code = code;
        this.httpStatus = httpStatus;
        this.message = message;
    }
}
