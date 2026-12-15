package com.example.shortlink.service;

import com.example.shortlink.dto.CreateLinkRequest;
import com.example.shortlink.vo.CreateLinkVO;
import com.example.shortlink.vo.LinkDetailVO;
import com.example.shortlink.vo.LinkItemVO;
import com.example.shortlink.vo.PageVO;

public interface LinkService {

    CreateLinkVO create(CreateLinkRequest request, Long tenantId);

    PageVO<LinkItemVO> page(long page, long size, Long tenantId);

    LinkDetailVO detail(String code, Long tenantId);

    /**
     * 跳转解析：返回长链接，不存在抛 404，失效或过期抛 410。
     */
    String resolve(String code);

    void delete(String code, Long tenantId);

    void assertOwnership(String code, Long tenantId);
}
