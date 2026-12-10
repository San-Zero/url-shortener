package com.urlshortener.backend.infrastructure.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import java.util.List;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    private static final String BEARER_AUTH = "bearerAuth";

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .info(new Info().title("URL Shortener API").version("v1"))
                .components(new Components()
                        .addSecuritySchemes(
                                BEARER_AUTH,
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_AUTH));
    }

    // POST /api/urls：匿名建立打開時，不帶 Authorization 也能建立（規則在 SecurityConfig 的授權規則）
    // annotation 寫不出 security: [{}, {"bearerAuth": []}]，只能改產生出來的 Operation；方法名由 ApiDocsIntegrationTest 釘住
    @Bean
    public OperationCustomizer optionalBearerAuthForCreateShortUrl() {
        return (operation, handlerMethod) -> {
            if (handlerMethod.getMethod().getName().equals("createShortUrl")) {
                operation.setSecurity(
                        List.of(new SecurityRequirement(), new SecurityRequirement().addList(BEARER_AUTH)));
            }
            return operation;
        };
    }
}
