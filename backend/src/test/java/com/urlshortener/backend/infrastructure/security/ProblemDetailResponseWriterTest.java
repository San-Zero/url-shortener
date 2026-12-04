package com.urlshortener.backend.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.json.ProblemDetailJacksonMixin;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

public class ProblemDetailResponseWriterTest {

    private final ObjectMapper objectMapper = JsonMapper.builder()
            .addMixIn(ProblemDetail.class, ProblemDetailJacksonMixin.class)
            .build();
    private final ProblemDetailResponseWriter writer = new ProblemDetailResponseWriter(objectMapper);
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    @Test
    void unauthorized_shouldWriteProblemWithBearerChallenge() throws IOException {
        writer.unauthorized(new MockHttpServletRequest("GET", "/api/urls/abc/stats"), response);

        assertThat(response.getHeader("WWW-Authenticate")).isEqualTo("Bearer");
        assertProblem(401, "Unauthorized", "/api/urls/abc/stats");
    }

    @Test
    void forbidden_shouldWriteProblem() throws IOException {
        writer.forbidden(new MockHttpServletRequest("GET", "/api/admin/x"), response);

        assertProblem(403, "Forbidden", "/api/admin/x");
    }

    @Test
    void tooManyRequests_shouldWriteProblemWithRetryAfter() throws IOException {
        long retryAfterSeconds = 7;
        writer.tooManyRequests(new MockHttpServletRequest("POST", "/api/auth/login"), response, retryAfterSeconds);

        assertThat(response.getHeader("Retry-After")).isEqualTo("7");
        assertProblem(429, "Too Many Requests", "/api/auth/login");
    }

    private void assertProblem(int status, String title, String instance) throws IOException {
        assertThat(response.getStatus()).isEqualTo(status);
        assertThat(response.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);

        JsonNode body = objectMapper.readTree(response.getContentAsByteArray());

        // 釘住整組 key：用 new ObjectMapper() 會多出 "properties"（沒有 ProblemDetailJacksonMixin）
        assertThat(body.propertyNames()).containsExactlyInAnyOrder("type", "title", "status", "detail", "instance");
        assertThat(body.get("type").asString()).isEqualTo("about:blank");
        assertThat(body.get("title").asString()).isEqualTo(title);
        assertThat(body.get("status").asInt()).isEqualTo(status);
        assertThat(body.get("detail").asString()).isNotBlank();
        assertThat(body.get("instance").asString()).isEqualTo(instance);
    }
}
