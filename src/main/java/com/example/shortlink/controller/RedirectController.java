package com.example.shortlink.controller;

import com.example.shortlink.common.BizException;
import com.example.shortlink.common.ErrorCode;
import com.example.shortlink.manager.StatsRecorder;
import com.example.shortlink.ratelimit.RateLimiter;
import com.example.shortlink.service.LinkService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

@RestController
@RequiredArgsConstructor
public class RedirectController {

    private final LinkService linkService;
    private final StatsRecorder statsRecorder;
    private final RateLimiter rateLimiter;

    @Value("${shortlink.rate-limit.redirect-qps:50}")
    private int redirectQps;

    @GetMapping("/{code:[a-zA-Z0-9]+}")
    public ResponseEntity<Void> redirect(@PathVariable String code, HttpServletRequest request) {
        if (code.length() < 4 || code.length() > 16) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }
        String ip = clientIp(request);
        rateLimiter.check("ip", ip, redirectQps);

        String longUrl = linkService.resolve(code);
        statsRecorder.record(code, ip);

        return ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create(longUrl))
                .build();
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
