package com.example.shortlink.controller;

import com.example.shortlink.auth.ApiKeyContext;
import com.example.shortlink.common.Result;
import com.example.shortlink.dto.CreateLinkRequest;
import com.example.shortlink.service.LinkService;
import com.example.shortlink.service.StatsService;
import com.example.shortlink.vo.CreateLinkVO;
import com.example.shortlink.vo.LinkDetailVO;
import com.example.shortlink.vo.LinkItemVO;
import com.example.shortlink.vo.PageVO;
import com.example.shortlink.vo.StatsVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@Tag(name = "短链管理")
@RestController
@RequestMapping("/api/v1/links")
@RequiredArgsConstructor
public class LinkController {

    private final LinkService linkService;
    private final StatsService statsService;

    @Operation(summary = "创建短链")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Result<CreateLinkVO> create(@Valid @RequestBody CreateLinkRequest request) {
        return Result.ok(linkService.create(request, ApiKeyContext.tenantId()));
    }

    @Operation(summary = "分页查询短链")
    @GetMapping
    public Result<PageVO<LinkItemVO>> page(@RequestParam(defaultValue = "1") long page,
                                           @RequestParam(defaultValue = "10") long size) {
        return Result.ok(linkService.page(page, size, ApiKeyContext.tenantId()));
    }

    @Operation(summary = "查询短链详情")
    @GetMapping("/{code}")
    public Result<LinkDetailVO> detail(@PathVariable String code) {
        return Result.ok(linkService.detail(code, ApiKeyContext.tenantId()));
    }

    @Operation(summary = "查询访问统计")
    @GetMapping("/{code}/stats")
    public Result<StatsVO> stats(@PathVariable String code,
                                 @RequestParam(required = false)
                                 @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                 @RequestParam(required = false)
                                 @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return Result.ok(statsService.query(code, from, to, ApiKeyContext.tenantId()));
    }

    @Operation(summary = "失效删除短链")
    @DeleteMapping("/{code}")
    public Result<Void> delete(@PathVariable String code) {
        linkService.delete(code, ApiKeyContext.tenantId());
        return Result.<Void>ok(null);
    }
}
