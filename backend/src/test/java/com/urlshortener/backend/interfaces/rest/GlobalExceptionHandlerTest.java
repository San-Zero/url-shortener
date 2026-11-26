package com.urlshortener.backend.interfaces.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.mock;

import com.urlshortener.backend.domain.exception.DuplicateAliasException;
import com.urlshortener.backend.domain.exception.DuplicateEmailException;
import com.urlshortener.backend.domain.exception.InvalidAliasException;
import com.urlshortener.backend.domain.exception.InvalidCredentialsException;
import com.urlshortener.backend.infrastructure.security.ProblemDetailResponseWriter;
import java.net.URI;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mock.http.MockHttpInputMessage;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

public class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler(mock(ProblemDetailResponseWriter.class));

    @Test
    void handleMethodArgumentNotValid_shouldSortMessagesPerField_whenErrorsArriveUnsorted() {
        BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(new Object(), "registerRequest");

        bindingResult.addError(new FieldError("registerRequest", "password", "size must be between 8 and 2147483647"));
        bindingResult.addError(new FieldError("registerRequest", "password", "must not be blank"));
        bindingResult.addError(new FieldError("registerRequest", "email", "must not be blank"));

        ProblemDetail problem = (ProblemDetail) handler.handleMethodArgumentNotValid(
                        new MethodArgumentNotValidException(null, bindingResult),
                        new HttpHeaders(),
                        HttpStatus.BAD_REQUEST,
                        null)
                .getBody();

        assertThat((List<?>) problem.getProperties().get("errors"))
                .extracting("field", "detail")
                .containsExactly(
                        tuple("email", "must not be blank"),
                        tuple("password", "must not be blank"),
                        tuple("password", "size must be between 8 and 2147483647"));
    }

    @Test
    void handleMethodArgumentNotValid_shouldPutNullMessageLast_whenDefaultMessageIsNull() {
        BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(new Object(), "registerRequest");

        bindingResult.addError(new FieldError("registerRequest", "password", null));
        bindingResult.addError(new FieldError("registerRequest", "password", "must not be blank"));

        ProblemDetail problem = (ProblemDetail) handler.handleMethodArgumentNotValid(
                        new MethodArgumentNotValidException(null, bindingResult),
                        new HttpHeaders(),
                        HttpStatus.BAD_REQUEST,
                        null)
                .getBody();

        assertThat((List<?>) problem.getProperties().get("errors"))
                .extracting("field", "detail")
                .containsExactly(tuple("password", "must not be blank"), tuple("password", null));
    }

    @Test
    void handleHttpMessageNotReadable_shouldReturnUnreadableBodyProblem() {
        ProblemDetail problem = (ProblemDetail) handler.handleHttpMessageNotReadable(
                        new HttpMessageNotReadableException("secret internals", new MockHttpInputMessage(new byte[0])),
                        new HttpHeaders(),
                        HttpStatus.BAD_REQUEST,
                        null)
                .getBody();

        assertThat(problem.getType()).isEqualTo(URI.create("/problems/unreadable-body"));
        assertThat(problem.getTitle()).isEqualTo("Unreadable Request Body");
        assertThat(problem.getDetail()).doesNotContain("secret internals");
    }

    @Test
    void handleDuplicateAlias_shouldReturnDuplicateAliasProblem() {
        ProblemDetail problem = handler.handleDuplicateAlias(new DuplicateAliasException("Alias abc is already taken"));

        assertThat(problem.getStatus()).isEqualTo(409);
        assertThat(problem.getType()).isEqualTo(URI.create("/problems/duplicate-alias"));
        assertThat(problem.getTitle()).isEqualTo("Duplicate Alias");
    }

    @Test
    void handleDuplicateEmail_shouldReturnDuplicateEmailProblem() {
        ProblemDetail problem =
                handler.handleDuplicateEmail(new DuplicateEmailException("Email abc@def.com is already taken"));

        assertThat(problem.getStatus()).isEqualTo(409);
        assertThat(problem.getType()).isEqualTo(URI.create("/problems/duplicate-email"));
        assertThat(problem.getTitle()).isEqualTo("Duplicate Email");
    }

    @Test
    void handleInvalidAlias_shouldReturnInvalidAliasProblem() {
        ProblemDetail problem = handler.handleInvalidAlias(new InvalidAliasException("Alias abc is invalid"));

        assertThat(problem.getStatus()).isEqualTo(400);
        assertThat(problem.getType()).isEqualTo(URI.create("/problems/invalid-alias"));
        assertThat(problem.getTitle()).isEqualTo("Invalid Alias");
    }

    @Test
    void handleInvalidCredentials_shouldReturnInvalidCredentialsProblem() {
        ProblemDetail problem =
                handler.handleInvalidCredentials(new InvalidCredentialsException("Invalid credentials"));

        assertThat(problem.getStatus()).isEqualTo(401);
        assertThat(problem.getType()).isEqualTo(URI.create("/problems/invalid-credentials"));
        assertThat(problem.getTitle()).isEqualTo("Invalid Credentials");
    }

    @Test
    void handleUnexpected_shouldReturnUnexpectedProblem() {
        ProblemDetail problem = handler.handleUnexpected(new RuntimeException("secret internals"));

        assertThat(problem.getStatus()).isEqualTo(500);
        assertThat(problem.getType()).isEqualTo(URI.create("about:blank"));
        assertThat(problem.getDetail()).doesNotContain("secret internals");
    }
}
