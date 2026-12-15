package com.example.shortlink.common;

import lombok.Data;
import org.slf4j.MDC;

@Data
public class Result<T> {

    private int code;
    private String message;
    private T data;
    private String traceId;

    public static <T> Result<T> ok(T data) {
        Result<T> result = new Result<>();
        result.setCode(ErrorCode.OK.getCode());
        result.setMessage(ErrorCode.OK.getMessage());
        result.setData(data);
        result.setTraceId(MDC.get("traceId"));
        return result;
    }

    public static Result<Void> fail(ErrorCode errorCode) {
        Result<Void> result = new Result<>();
        result.setCode(errorCode.getCode());
        result.setMessage(errorCode.getMessage());
        result.setTraceId(MDC.get("traceId"));
        return result;
    }

    public static Result<Void> fail(int code, String message) {
        Result<Void> result = new Result<>();
        result.setCode(code);
        result.setMessage(message);
        result.setTraceId(MDC.get("traceId"));
        return result;
    }
}
