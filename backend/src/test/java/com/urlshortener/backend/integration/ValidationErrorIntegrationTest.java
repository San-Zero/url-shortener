package com.urlshortener.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
public class ValidationErrorIntegrationTest extends IntegrationTestBase {

    @Autowired
    TestRestTemplate restTemplate;

    @Test
    void register_shouldReturn400WithAllMessages_whenPasswordIsEmpty() throws JsonProcessingException {
        ResponseEntity<String> response = restTemplate.postForEntity(
                "/api/auth/register", Map.of("email", "blank-password@example.com", "password", ""), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);

        JsonNode problem = new ObjectMapper().readTree(response.getBody());
        assertThat(problem.get("type").asText()).isEqualTo("/problems/validation-error");
        assertThat(problem.get("errors"))
                .extracting(e -> e.get("field").asText(), e -> e.get("detail").asText())
                .containsExactly(
                        tuple("password", "must not be blank"),
                        tuple("password", "password must be at least 15 characters"));
    }

    @Test
    void register_shouldReturn400WithAllMessages_whenPasswordIsWhitespaceOnly() throws JsonProcessingException {
        ResponseEntity<String> response = restTemplate.postForEntity(
                "/api/auth/register", Map.of("email", "blank-password@example.com", "password", " "), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);

        JsonNode problem = new ObjectMapper().readTree(response.getBody());
        assertThat(problem.get("type").asText()).isEqualTo("/problems/validation-error");
        assertThat(problem.get("errors"))
                .extracting(e -> e.get("field").asText(), e -> e.get("detail").asText())
                .containsExactly(
                        tuple("password", "must not be blank"),
                        tuple("password", "password must be at least 15 characters"));
    }

    @Test
    void register_shouldReturn400WithAllMessages_whenEmailIsWhitespaceOnly() throws JsonProcessingException {
        ResponseEntity<String> response = restTemplate.postForEntity(
                "/api/auth/register", Map.of("email", " ", "password", "correct-horse-battery"), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);

        JsonNode problem = new ObjectMapper().readTree(response.getBody());

        assertThat(problem.get("type").asText()).isEqualTo("/problems/validation-error");
        assertThat(problem.get("errors"))
                .extracting(e -> e.get("field").asText(), e -> e.get("detail").asText())
                .containsExactly(
                        tuple("email", "must be a well-formed email address"), tuple("email", "must not be blank"));
    }
}
