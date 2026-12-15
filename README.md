# ShortLink · 短链服务

![Java](https://img.shields.io/badge/Java-17-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.2.5-brightgreen)
![Redis](https://img.shields.io/badge/Redis-6%2B-red)
![MySQL](https://img.shields.io/badge/MySQL-8.0-blue)
![License](https://img.shields.io/badge/License-MIT-green)

基于 Spring Boot + Redis + MySQL 的短链服务，支持短码生成、302 跳转、访问统计、开放 API 与限流。

> 项目状态：开发中。以下为功能设计与实现清单，完成后可将对应项标记为已完成。

## 功能特性

### 短链管理

- 长链接生成短码，支持自定义短码（6-12 位字母数字）
- 支持设置过期时间，到期自动失效
- 支持逻辑删除，保留统计数据
- 分页查询当前租户的短链列表、查看单条详情
- 创建接口支持 `requestId` 幂等，重复提交返回同一结果

### 短码跳转

- `GET /{code}` 返回 302 跳转到原始链接
- Redis 缓存优先，命中直接跳转，不回源数据库
- 布隆过滤器 + 空值缓存防缓存穿透
- 缓存未命中回源 MySQL 并回填缓存
- 短链不存在返回 404，已过期或已失效返回 410

### 短码生成

- Redis 号段模式发号器，批量取号减少 Redis 往返
- Base62 编码生成短码，配合随机混淆位避免被顺序遍历
- 数据库唯一索引兜底，冲突自动重新取号重试
- 号段耗尽时自动向 Redis 追加，避免取号阻塞

### 访问统计

- 跳转时 Redis 计数，不阻塞主链路
- 定时任务批量落库，避免高频写 MySQL
- 按天记录 PV，UV 使用 HyperLogLog 估算
- 提供按日期范围查询统计数据的接口

### 开放接口与安全

- REST 开放 API，支持第三方系统接入
- API Key + HMAC-SHA256 签名鉴权
- 时间戳窗口（±5 分钟）+ nonce 一次性校验，防重放
- 多租户隔离，短链与统计数据按租户隔离
- 长链接协议、长度、黑名单校验，防恶意跳转

### 限流与稳定性

- 基于 Redis + Lua 的限流，按租户和 IP 维度
- 创建接口与跳转接口分开限流，避免互相影响
- 统一响应结构、统一错误码、全局异常处理
- 接口文档：Knife4j / OpenAPI 3

## 技术栈

| 类别 | 技术 |
| --- | --- |
| 语言 | Java 17 |
| 框架 | Spring Boot 3.x、Spring MVC |
| 持久层 | MyBatis-Plus、MySQL 8 |
| 缓存 | Redis、Redisson（布隆过滤器） |
| 限流 | Redis + Lua 脚本 |
| 工具 | Lombok |
| 文档 | Knife4j（OpenAPI 3） |
| 构建 | Maven |

## 系统架构

```
┌─────────────┐
│   客户端     │  浏览器 / 第三方系统 / 移动端
└──────┬──────┘
       │ HTTPS
┌──────▼──────────────────────────────┐
│  接入层：Controller / 全局异常 / 统一响应  │
│  鉴权过滤器：API Key + HMAC 签名校验       │
│  限流拦截器：Redis + Lua                 │
└──────┬──────────────────────────────┘
       │
┌──────▼──────────┐      ┌──────────────┐
│   应用服务层      │─────▶│    Redis      │
│  创建/跳转/统计   │      │ 缓存 / 号段 /  │
│  短链管理        │      │ 计数 / 限流    │
└──────┬──────────┘      └──────────────┘
       │
┌──────▼──────────┐
│   MySQL 8        │
│  短链表 / 统计表  │
└─────────────────┘
```

## 核心设计

### 短码生成

1. 应用启动或号段耗尽时，从 Redis `INCRBY shortlink:segment {step}` 获取一段可用 ID；
2. ID 经 Base62 编码为 6-7 位短码，并拼接随机混淆位；
3. 写入 `t_short_link`，依赖 `uk_short_code` 唯一索引兜底；
4. 唯一键冲突时重新取号重试，最多 3 次。

不使用自增 ID 直接转 62 进制，避免短码被顺序遍历。

### 缓存设计

| 场景 | 方案 |
| --- | --- |
| 正常读取 | `link:code:{code}` 缓存长链接，TTL 24 小时 |
| 缓存穿透 | 布隆过滤器前置判断 + 空值缓存（TTL 60 秒） |
| 缓存击穿 | 热点 key 过期回源，当前通过短 TTL 与限流缓解，后续可加互斥锁重建 |
| 缓存一致性 | 先更新数据库，再删除缓存，异常记录日志 |

### 统计设计

- 跳转时执行 `HINCRBY stats:{code}:{date} pv 1`，UV 使用 `PFADD`；
- 定时任务每分钟将 Redis 计数批量写入 `t_link_stats`；
- 查询时按 `stat_date` 聚合，单次查询范围不超过 90 天。

### 鉴权设计

请求头：

```
X-Api-Key: ak_xxxxxxxx
X-Timestamp: 1765000000
X-Nonce: 8f3c1a...
X-Sign: <hex>
```

签名算法：

```
sign = HMAC-SHA256(secret,
       method + "\n" + path + "\n" + timestamp + "\n" + nonce + "\n" + sha256(body))
```

校验流程：API Key 是否存在且启用 → 重算签名比对 → 时间戳在 ±5 分钟内 → nonce 未使用（Redis SETNX，5 分钟过期）→ 通过后进入限流。

## 数据库设计

### t_short_link

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | bigint | 主键 |
| short_code | varchar(16) | 短码，唯一索引 |
| long_url | varchar(2048) | 原始链接 |
| tenant_id | bigint | 租户 ID |
| status | tinyint | 1 正常，0 失效 |
| expire_at | datetime | 过期时间，空表示长期有效 |
| created_at | datetime | 创建时间 |
| updated_at | datetime | 更新时间 |

### t_link_stats

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | bigint | 主键 |
| short_code | varchar(16) | 短码 |
| stat_date | date | 统计日期 |
| pv | bigint | 访问量 |
| uv | bigint | 独立访客估算值 |

唯一索引：`uk_code_date (short_code, stat_date)`

### t_api_key

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | bigint | 主键 |
| api_key | varchar(64) | 开放平台 Key，唯一索引 |
| api_secret | varchar(128) | 密钥（加密存储） |
| tenant_id | bigint | 所属租户 |
| qps_limit | int | QPS 配额 |
| status | tinyint | 1 启用，0 禁用 |

## 接口列表

| 接口 | 方法 | 路径 | 鉴权 |
| --- | --- | --- | --- |
| 创建短链 | POST | `/api/v1/links` | API Key + 签名 |
| 短码跳转 | GET | `/{code}` | 公开，按 IP 限流 |
| 短链详情 | GET | `/api/v1/links/{code}` | API Key + 签名 |
| 访问统计 | GET | `/api/v1/links/{code}/stats` | API Key + 签名 |
| 失效删除 | DELETE | `/api/v1/links/{code}` | API Key + 签名 |

> 详细的接口设计（含时序图）见 [docs/接口设计方案.pdf](docs/接口设计方案.pdf)。

### 创建短链示例

```http
POST /api/v1/links
Content-Type: application/json
X-Api-Key: ak_xxxxxxxx
X-Timestamp: 1765000000
X-Nonce: 8f3c1a...
X-Sign: 9d2f...

{
  "longUrl": "https://example.com/activity/2026?id=123",
  "customCode": "spring2026",
  "expireAt": "2026-12-31T23:59:59",
  "requestId": "9f2c1e7a-..."
}
```

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "shortCode": "spring2026",
    "shortUrl": "https://s.example.com/spring2026",
    "expireAt": "2026-12-31T23:59:59"
  }
}
```

### 统一响应

```json
{
  "code": 0,
  "message": "ok",
  "data": {},
  "traceId": "7f3c9a..."
}
```

### 错误码

| code | HTTP | 含义 |
| --- | --- | --- |
| 0 | 200 / 201 | 成功 |
| 40001 | 400 | 参数缺失或格式错误 |
| 40101 | 401 | 签名校验失败 |
| 40102 | 401 | API Key 无效或已禁用 |
| 40301 | 403 | 无权操作该短链 |
| 40401 | 404 | 短码不存在 |
| 40901 | 409 | 自定义短码已被占用 |
| 41001 | 410 | 短链已过期或已失效 |
| 42901 | 429 | 触发限流或超出配额 |
| 50000 | 500 | 系统内部错误 |

## 快速开始

### 环境要求

- JDK 17+
- Maven 3.8+
- MySQL 8.0+
- Redis 6.0+

### 本地运行

```bash
# 1. 创建数据库并导入表结构
mysql -uroot -p -e "CREATE DATABASE shortlink DEFAULT CHARSET utf8mb4;"
mysql -uroot -p shortlink < sql/schema.sql

# 2. 修改配置
# src/main/resources/application-dev.yml 中配置 MySQL、Redis 连接信息

# 3. 启动
mvn spring-boot:run

# 4. 访问接口文档
# http://localhost:8080/doc.html
```

### 配置示例
```yaml
spring:
  datasource:
    url: jdbc:mysql://127.0.0.1:3306/shortlink?useUnicode=true&characterEncoding=utf8
    username: root
    password: your_password
  data:
    redis:
      host: 127.0.0.1
      port: 6379

shortlink:
  domain: https://s.example.com
  segment:
    step: 1000
```

### 签名调用示例

```bash
# 使用 schema.sql 中的演示密钥 ak_demo / secret_demo
python3 scripts/sign_demo.py
```

脚本会按 `HMAC-SHA256(method + path + timestamp + nonce + sha256(body))` 生成签名并调用创建接口。

## 目录结构

```
shortlink
├── src/main/java/com/example/shortlink
│   ├── auth            # API Key + HMAC 鉴权、请求体缓存
│   ├── common          # 统一响应、错误码、异常处理、TraceId
│   ├── config          # MyBatis-Plus、OpenAPI、WebMvc 配置
│   ├── controller      # 短链管理、短码跳转
│   ├── dto             # 请求参数
│   ├── entity          # 数据库实体
│   ├── manager         # 号段、短码、布隆过滤器、统计写入
│   ├── mapper          # MyBatis-Plus Mapper
│   ├── ratelimit       # Redis + Lua 限流
│   ├── service         # 业务接口与实现
│   ├── task            # 统计落库定时任务
│   ├── util            # Base62 编码
│   └── vo              # 响应对象
├── src/main/resources
│   ├── application.yml
│   └── lua/rate_limit.lua
├── src/test/java       # 单元测试
├── sql/schema.sql
├── docs                # 接口设计方案
└── pom.xml
```

## 开发计划

- [x] 项目初始化、统一响应与异常处理
- [x] 短链创建与自定义短码
- [x] 短码跳转与 Redis 缓存
- [x] 布隆过滤器与空值缓存
- [x] 号段发号器与 Base62
- [x] 访问统计与定时落库
- [x] API Key + HMAC 鉴权
- [x] Redis + Lua 限流
- [x] Knife4j 接口文档
- [ ] 压测与性能数据补充

## 后续优化

- 分库分表支撑海量短链存储
- 多级缓存（本地 Caffeine + Redis）
- 统计明细异步化（MQ）
- 短链域名多活与灰度
- 监控告警（Prometheus + Grafana）

## License

MIT
