package com.urlshortener.backend.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
@TestPropertySource(properties = {"springdoc.api-docs.enabled=true"})
public class ApiDocsIntegrationTest extends IntegrationTestBase {

    @SuppressWarnings("SpringJavaInjectionPointsAutowiringInspection")
    @Autowired
    MockMvc mockMvc;

    @Test
    void apiDocs_shouldBePublicWhenEnabled() throws Exception {
        mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
    }

    @Test
    void protectedEndpoint_shouldInheritGlobalBearerAuth() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                // 規則還在：全域要求 bearerAuth
                .andExpect(jsonPath("$.security[0].bearerAuth").exists())
                // 受保護的 endpoint 沒有自己蓋掉規則（全域＋排除：只有公開的才標）
                .andExpect(jsonPath("$.paths['/api/urls/{code}/stats'].get.security")
                        .doesNotExist());
    }

    @Test
    void createShortUrl_shouldDocumentLoginAsOptional() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                // {}：不認證也可以；bearerAuth：帶 token 也可以——滿足其中一個就行
                .andExpect(
                        jsonPath("$.paths['/api/urls'].post.security.length()").value(2))
                .andExpect(jsonPath("$.paths['/api/urls'].post.security[0]").isEmpty())
                .andExpect(jsonPath("$.paths['/api/urls'].post.security[1].bearerAuth")
                        .exists())
                .andExpect(
                        jsonPath("$.paths['/api/urls'].post.responses['401']").exists())
                .andExpect(
                        jsonPath("$.paths['/api/urls'].post.responses['429']").exists());
    }

    @ParameterizedTest
    @CsvSource({
        "/api/auth/register, post",
        "/api/auth/login, post",
        "/{shortCode}, get",
        "/api/auth/refresh, post",
        "/api/auth/logout, post"
    })
    void publicEndpoint_shouldOptOutOfBearerAuth(String path, String method) throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['%s'].%s.security", path, method).isArray())
                .andExpect(jsonPath("$.paths['%s'].%s.security", path, method).isEmpty());
    }

    @ParameterizedTest
    @CsvSource({
        "/api/urls, post, 201",
        "/api/urls, get, 200",
        "/api/auth/login, post, 200",
        "/api/urls/{code}/stats, get, 200",
        "/api/auth/refresh, post, 200",
        "/api/auth/logout, post, 204"
    })
    void endpointWithApiResponse_shouldStillDocument200(String path, String method, String status) throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['%s'].%s.responses['%s']", path, method, status)
                        .exists());
    }

    @Test
    void errorSchemas_shouldMatchProblemDetailsOnTheWire() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                // ProblemDetail.class 會產生實際回應沒有的 properties 欄位（springdoc 看不到 Jackson mixin）
                .andExpect(jsonPath("$.components.schemas.ProblemDetail").doesNotExist())
                .andExpect(jsonPath("$.components.schemas.ValidationProblem.properties.errors.items['$ref']")
                        .value("#/components/schemas/FieldViolation"))
                .andExpect(jsonPath("$.components.schemas.FieldViolation.properties.field")
                        .exists())
                .andExpect(jsonPath("$.components.schemas.FieldViolation.properties.detail")
                        .exists())
                .andExpect(jsonPath(
                                "$.paths['/api/urls'].post.responses['400'].content['application/problem+json'].schema['$ref']")
                        .value("#/components/schemas/ValidationProblem"))
                .andExpect(jsonPath(
                                "$.paths['/api/urls'].get.responses['400'].content['application/problem+json'].schema['$ref']")
                        .value("#/components/schemas/ValidationProblem"));
        ;
    }
}
