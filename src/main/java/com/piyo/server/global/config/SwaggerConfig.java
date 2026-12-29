package com.piyo.server.global.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** PiYO API 문서의 메타데이터를 설정한다. */
@Configuration
public class SwaggerConfig {

    /** Swagger UI가 사용하는 OpenAPI 문서를 생성한다. */
    @Bean
    public OpenAPI piyoOpenAPI() {
        return new OpenAPI().info(new Info().title("PiYO API").version("v1"));
    }
}
