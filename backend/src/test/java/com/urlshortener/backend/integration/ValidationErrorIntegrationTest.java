package com.urlshortener.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class ValidationErrorIntegrationTest extends IntegrationTestBase {

    @Autowired
    TestRestTemplate restTemplate;

    @Test
    void register_shouldReturn400WithAllMessages_whenPasswordIsEmpty() throws JsonProcessingException {
        ResponseEntity<String> response = restTemplate.postForEntity(
                "/api/auth/register", Map.of("email", "blank-password@example.com", "password", ""), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);

        JsonNode body = new ObjectMapper().readTree(response.getBody());
        assertThat(body.get("error").asText()).isEqualTo("VALIDATION_ERROR");
        assertThat(body.at("/fields/password"))
                .extracting(JsonNode::asText)
                .containsExactly("must not be blank", "password must be at least 8 characters");
    }

    @Test
    void register_shouldReturn400WithAllMessages_whenPasswordIsWhitespaceOnly() throws JsonProcessingException {
        ResponseEntity<String> response = restTemplate.postForEntity(
                "/api/auth/register", Map.of("email", "blank-password@example.com", "password", " "), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);

        JsonNode body = new ObjectMapper().readTree(response.getBody());
        assertThat(body.get("error").asText()).isEqualTo("VALIDATION_ERROR");
        assertThat(body.at("/fields/password"))
                .extracting(JsonNode::asText)
                .containsExactly("must not be blank", "password must be at least 8 characters");
    }

    @Test
    void register_shouldReturn400WithAllMessages_whenEmailIsWhitespaceOnly() throws JsonProcessingException {
        ResponseEntity<String> response = restTemplate.postForEntity(
                "/api/auth/register", Map.of("email", " ", "password", "password123"), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);

        JsonNode body = new ObjectMapper().readTree(response.getBody());
        assertThat(body.get("error").asText()).isEqualTo("VALIDATION_ERROR");
        assertThat(body.at("/fields/email"))
                .extracting(JsonNode::asText)
                .containsExactly("must be a well-formed email address", "must not be blank");
    }
}
