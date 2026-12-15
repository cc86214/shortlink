package com.example.shortlink.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.shortlink.common.BizException;
import com.example.shortlink.common.ErrorCode;
import com.example.shortlink.dto.CreateLinkRequest;
import com.example.shortlink.entity.ShortLink;
import com.example.shortlink.manager.BloomFilterManager;
import com.example.shortlink.manager.ShortCodeGenerator;
import com.example.shortlink.mapper.LinkStatsMapper;
import com.example.shortlink.mapper.ShortLinkMapper;
import com.example.shortlink.service.LinkService;
import com.example.shortlink.vo.CreateLinkVO;
import com.example.shortlink.vo.LinkDetailVO;
import com.example.shortlink.vo.LinkItemVO;
import com.example.shortlink.vo.PageVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.net.URI;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class LinkServiceImpl implements LinkService {

    private static final String CACHE_PREFIX = "link:code:";
    private static final String NULL_VALUE = "__NULL__";
    private static final String GONE_VALUE = "__GONE__";
    private static final String IDEMPOTENT_PREFIX = "idem:link:";
    private static final Duration IDEMPOTENT_TTL = Duration.ofHours(24);
    private static final Duration DEFAULT_CACHE_TTL = Duration.ofHours(24);
    private static final Duration NULL_CACHE_TTL = Duration.ofSeconds(60);

    private final ShortLinkMapper shortLinkMapper;
    private final LinkStatsMapper linkStatsMapper;
    private final ShortCodeGenerator shortCodeGenerator;
    private final BloomFilterManager bloomFilterManager;
    private final StringRedisTemplate redisTemplate;

    @Value("${shortlink.domain}")
    private String domain;

    @Value("${shortlink.blacklist:}")
    private String blacklist;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CreateLinkVO create(CreateLinkRequest request, Long tenantId) {
        String longUrl = request.longUrl().trim();
        validateUrl(longUrl);

        LocalDateTime expireAt = request.expireAt();
        if (expireAt != null && !expireAt.isAfter(LocalDateTime.now())) {
            throw new BizException(ErrorCode.PARAM_ERROR, "过期时间必须晚于当前时间");
        }

        if (StringUtils.hasText(request.requestId())) {
            String idempotentKey = idempotentKey(tenantId, request.requestId());
            String cachedCode = redisTemplate.opsForValue().get(idempotentKey);
            if (StringUtils.hasText(cachedCode)) {
                ShortLink exist = findByCode(cachedCode);
                if (exist != null && exist.getStatus() != null && exist.getStatus() == 1) {
                    return toCreateVO(exist);
                }
            }
        }

        ShortLink link = new ShortLink();
        link.setLongUrl(longUrl);
        link.setTenantId(tenantId);
        link.setStatus(1);
        link.setExpireAt(expireAt);

        if (StringUtils.hasText(request.customCode())) {
            if (exists(request.customCode())) {
                throw new BizException(ErrorCode.CODE_CONFLICT);
            }
            link.setShortCode(request.customCode());
            try {
                shortLinkMapper.insert(link);
            } catch (DuplicateKeyException e) {
                throw new BizException(ErrorCode.CODE_CONFLICT);
            }
        } else {
            insertWithGeneratedCode(link);
        }

        cacheLink(link);
        bloomFilterManager.add(link.getShortCode());

        if (StringUtils.hasText(request.requestId())) {
            redisTemplate.opsForValue().set(idempotentKey(tenantId, request.requestId()),
                    link.getShortCode(), IDEMPOTENT_TTL);
        }
        return toCreateVO(link);
    }

    @Override
    public PageVO<LinkItemVO> page(long page, long size, Long tenantId) {
        long current = Math.max(page, 1);
        long pageSize = Math.min(Math.max(size, 1), 100);
        Page<ShortLink> result = shortLinkMapper.selectPage(new Page<>(current, pageSize),
                Wrappers.<ShortLink>lambdaQuery()
                        .eq(ShortLink::getTenantId, tenantId)
                        .eq(ShortLink::getStatus, 1)
                        .orderByDesc(ShortLink::getCreatedAt));
        List<LinkItemVO> records = result.getRecords().stream()
                .map(item -> new LinkItemVO(item.getShortCode(), item.getLongUrl(), item.getStatus(),
                        item.getCreatedAt(), item.getExpireAt()))
                .toList();
        return new PageVO<>(result.getTotal(), result.getCurrent(), result.getSize(), records);
    }

    @Override
    public LinkDetailVO detail(String code, Long tenantId) {
        ShortLink link = requireOwned(code, tenantId);
        long pv = linkStatsMapper.sumPv(code);
        return new LinkDetailVO(link.getShortCode(), link.getLongUrl(), link.getStatus(),
                pv, link.getCreatedAt(), link.getExpireAt());
    }

    @Override
    public String resolve(String code) {
        String cached = redisTemplate.opsForValue().get(CACHE_PREFIX + code);
        if (cached != null) {
            if (NULL_VALUE.equals(cached)) {
                throw new BizException(ErrorCode.NOT_FOUND);
            }
            if (GONE_VALUE.equals(cached)) {
                throw new BizException(ErrorCode.GONE);
            }
            return cached;
        }

        if (!bloomFilterManager.mightContain(code)) {
            cacheNull(code);
            throw new BizException(ErrorCode.NOT_FOUND);
        }

        ShortLink link = findByCode(code);
        if (link == null) {
            cacheNull(code);
            throw new BizException(ErrorCode.NOT_FOUND);
        }
        if (link.getStatus() == null || link.getStatus() != 1) {
            cacheGone(code);
            throw new BizException(ErrorCode.GONE);
        }
        if (link.getExpireAt() != null && !link.getExpireAt().isAfter(LocalDateTime.now())) {
            cacheGone(code);
            throw new BizException(ErrorCode.GONE);
        }

        cacheLink(link);
        return link.getLongUrl();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(String code, Long tenantId) {
        ShortLink link = requireOwned(code, tenantId);
        ShortLink update = new ShortLink();
        update.setId(link.getId());
        update.setStatus(0);
        shortLinkMapper.updateById(update);
        redisTemplate.delete(CACHE_PREFIX + code);
    }

    @Override
    public void assertOwnership(String code, Long tenantId) {
        requireOwned(code, tenantId);
    }

    private void insertWithGeneratedCode(ShortLink link) {
        for (int i = 0; i < 3; i++) {
            link.setShortCode(shortCodeGenerator.next());
            try {
                shortLinkMapper.insert(link);
                return;
            } catch (DuplicateKeyException e) {
                log.warn("short code conflict, retry. code={}", link.getShortCode());
            }
        }
        throw new BizException(ErrorCode.SYSTEM_ERROR, "短码生成失败，请重试");
    }

    private ShortLink requireOwned(String code, Long tenantId) {
        ShortLink link = findByCode(code);
        if (link == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }
        if (!link.getTenantId().equals(tenantId)) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
        return link;
    }

    private ShortLink findByCode(String code) {
        return shortLinkMapper.selectOne(Wrappers.<ShortLink>lambdaQuery()
                .eq(ShortLink::getShortCode, code));
    }

    private boolean exists(String code) {
        return shortLinkMapper.selectCount(Wrappers.<ShortLink>lambdaQuery()
                .eq(ShortLink::getShortCode, code)) > 0;
    }

    private void validateUrl(String longUrl) {
        URI uri;
        try {
            uri = URI.create(longUrl);
        } catch (IllegalArgumentException e) {
            throw new BizException(ErrorCode.PARAM_ERROR, "链接格式不合法");
        }
        String scheme = uri.getScheme();
        if (scheme == null || !("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))) {
            throw new BizException(ErrorCode.PARAM_ERROR, "仅支持 http/https 链接");
        }
        if (uri.getHost() == null) {
            throw new BizException(ErrorCode.PARAM_ERROR, "链接缺少主机名");
        }
        String host = uri.getHost().toLowerCase();
        if (StringUtils.hasText(blacklist)) {
            for (String blocked : blacklist.split(",")) {
                String blockedDomain = blocked.trim().toLowerCase();
                if (!blockedDomain.isEmpty()
                        && (host.equals(blockedDomain) || host.endsWith("." + blockedDomain))) {
                    throw new BizException(ErrorCode.PARAM_ERROR, "该域名不允许生成短链");
                }
            }
        }
    }

    private void cacheLink(ShortLink link) {
        Duration ttl = cacheTtl(link.getExpireAt());
        if (ttl.getSeconds() <= 0) {
            return;
        }
        redisTemplate.opsForValue().set(CACHE_PREFIX + link.getShortCode(), link.getLongUrl(), ttl);
    }

    private void cacheNull(String code) {
        redisTemplate.opsForValue().set(CACHE_PREFIX + code, NULL_VALUE, NULL_CACHE_TTL);
    }

    private void cacheGone(String code) {
        redisTemplate.opsForValue().set(CACHE_PREFIX + code, GONE_VALUE, NULL_CACHE_TTL);
    }

    private Duration cacheTtl(LocalDateTime expireAt) {
        Duration ttl = DEFAULT_CACHE_TTL;
        if (expireAt != null) {
            Duration remain = Duration.between(LocalDateTime.now(), expireAt);
            if (remain.compareTo(ttl) < 0) {
                ttl = remain;
            }
        }
        return ttl;
    }

    private String idempotentKey(Long tenantId, String requestId) {
        return IDEMPOTENT_PREFIX + tenantId + ":" + requestId;
    }

    private CreateLinkVO toCreateVO(ShortLink link) {
        String base = domain.endsWith("/") ? domain.substring(0, domain.length() - 1) : domain;
        return new CreateLinkVO(link.getShortCode(), base + "/" + link.getShortCode(), link.getExpireAt());
    }
}
