package com.example.shortlink.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * 缓存请求体，供鉴权拦截器计算签名，同时保证 Controller 仍能读取 Body。
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class CachedBodyFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        if (request instanceof CachedBodyRequestWrapper) {
            filterChain.doFilter(request, response);
            return;
        }
        CachedBodyRequestWrapper wrapper = new CachedBodyRequestWrapper(request);
        filterChain.doFilter(wrapper, response);
    }
}
