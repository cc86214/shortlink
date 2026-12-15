package com.example.shortlink.auth;

import com.example.shortlink.common.BizException;
import com.example.shortlink.common.ErrorCode;
import com.example.shortlink.entity.ApiKeyEntity;
import com.example.shortlink.mapper.ApiKeyMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.Duration;

@Component
@RequiredArgsConstructor
public class ApiKeyAuthInterceptor implements HandlerInterceptor {

    private static final long MAX_CLOCK_SKEW_SECONDS = 300;
    private static final String NONCE_PREFIX = "auth:nonce:";

    private final ApiKeyMapper apiKeyMapper;
    private final StringRedisTemplate redisTemplate;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String apiKey = request.getHeader("X-Api-Key");
        String timestamp = request.getHeader("X-Timestamp");
        String nonce = request.getHeader("X-Nonce");
        String sign = request.getHeader("X-Sign");

        if (!StringUtils.hasText(apiKey)) {
            throw new BizException(ErrorCode.API_KEY_INVALID, "缺少 X-Api-Key");
        }
        if (!StringUtils.hasText(timestamp) || !StringUtils.hasText(nonce) || !StringUtils.hasText(sign)) {
            throw new BizException(ErrorCode.SIGN_ERROR, "缺少签名参数");
        }
        if (nonce.length() > 64) {
            throw new BizException(ErrorCode.SIGN_ERROR, "nonce 过长");
        }

        long requestTime;
        try {
            requestTime = Long.parseLong(timestamp);
        } catch (NumberFormatException e) {
            throw new BizException(ErrorCode.SIGN_ERROR, "时间戳格式错误");
        }
        if (Math.abs(System.currentTimeMillis() / 1000 - requestTime) > MAX_CLOCK_SKEW_SECONDS) {
            throw new BizException(ErrorCode.SIGN_ERROR, "请求已过期");
        }

        ApiKeyEntity apiKeyEntity = apiKeyMapper.selectOne(Wrappers.<ApiKeyEntity>lambdaQuery()
                .eq(ApiKeyEntity::getApiKey, apiKey)
                .eq(ApiKeyEntity::getStatus, 1));
        if (apiKeyEntity == null) {
            throw new BizException(ErrorCode.API_KEY_INVALID);
        }

        byte[] body = request instanceof CachedBodyRequestWrapper wrapper ? wrapper.getCachedBody() : new byte[0];
        String expected = HmacUtils.sign(apiKeyEntity.getApiSecret(), request.getMethod(),
                request.getRequestURI(), timestamp, nonce, body);
        if (!HmacUtils.equals(expected, sign)) {
            throw new BizException(ErrorCode.SIGN_ERROR);
        }

        String nonceKey = NONCE_PREFIX + apiKey + ":" + nonce;
        Boolean firstUse = redisTemplate.opsForValue().setIfAbsent(nonceKey, "1", Duration.ofMinutes(5));
        if (!Boolean.TRUE.equals(firstUse)) {
            throw new BizException(ErrorCode.SIGN_ERROR, "重复请求");
        }

        ApiKeyContext.set(new AuthInfo(apiKeyEntity.getTenantId(), apiKey, apiKeyEntity.getQpsLimit()));
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        ApiKeyContext.clear();
    }
}
