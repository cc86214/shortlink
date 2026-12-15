package com.example.shortlink.ratelimit;

import com.example.shortlink.auth.ApiKeyContext;
import com.example.shortlink.auth.AuthInfo;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
@RequiredArgsConstructor
public class RateLimitInterceptor implements HandlerInterceptor {

    private final RateLimiter rateLimiter;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        AuthInfo authInfo = ApiKeyContext.get();
        if (authInfo == null) {
            return true;
        }
        int limit = authInfo.qpsLimit() <= 0 ? 10 : authInfo.qpsLimit();
        rateLimiter.check("api", authInfo.apiKey(), limit);
        return true;
    }
}
