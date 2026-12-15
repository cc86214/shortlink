-- 短链服务表结构
CREATE DATABASE IF NOT EXISTS shortlink DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE shortlink;

DROP TABLE IF EXISTS t_short_link;
CREATE TABLE t_short_link (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    short_code  VARCHAR(16)  NOT NULL COMMENT '短码',
    long_url    VARCHAR(2048) NOT NULL COMMENT '原始链接',
    tenant_id   BIGINT       NOT NULL DEFAULT 1 COMMENT '租户 ID',
    status      TINYINT      NOT NULL DEFAULT 1 COMMENT '1 正常 0 失效',
    expire_at   DATETIME     DEFAULT NULL COMMENT '过期时间，空表示长期有效',
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_short_code (short_code),
    KEY idx_tenant_created (tenant_id, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='短链表';

DROP TABLE IF EXISTS t_link_stats;
CREATE TABLE t_link_stats (
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    short_code VARCHAR(16) NOT NULL COMMENT '短码',
    stat_date  DATE        NOT NULL COMMENT '统计日期',
    pv         BIGINT      NOT NULL DEFAULT 0 COMMENT '访问量',
    uv         BIGINT      NOT NULL DEFAULT 0 COMMENT '独立访客估算值',
    PRIMARY KEY (id),
    UNIQUE KEY uk_code_date (short_code, stat_date)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='短链访问统计表';

DROP TABLE IF EXISTS t_api_key;
CREATE TABLE t_api_key (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    api_key    VARCHAR(64)  NOT NULL COMMENT '开放平台 Key',
    api_secret VARCHAR(128) NOT NULL COMMENT '密钥',
    tenant_id  BIGINT       NOT NULL COMMENT '所属租户',
    qps_limit  INT          NOT NULL DEFAULT 10 COMMENT 'QPS 配额',
    status     TINYINT      NOT NULL DEFAULT 1 COMMENT '1 启用 0 禁用',
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_api_key (api_key)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='开放接口密钥表';

-- 演示用密钥，生产环境请替换
INSERT INTO t_api_key (api_key, api_secret, tenant_id, qps_limit, status)
VALUES ('ak_demo', 'secret_demo', 1, 10, 1);
