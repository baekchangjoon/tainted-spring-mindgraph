package com.tainted.mindgraph.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {
    @Bean
    public OpenAPI mindgraphOpenApi() {
        return new OpenAPI().info(new Info()
                .title("mindgraph-service API")
                .version("0.1.0")
                .description("일기 → 규칙기반 마음 그래프 변환, 그래프 조회"));
    }
}
