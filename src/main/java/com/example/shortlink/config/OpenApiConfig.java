package com.example.shortlink.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI shortLinkOpenAPI() {
        return new OpenAPI().info(new Info()
                .title("ShortLink API")
                .description("短链服务接口文档：创建、跳转、详情、统计、失效")
                .version("1.0.0"));
    }
}
