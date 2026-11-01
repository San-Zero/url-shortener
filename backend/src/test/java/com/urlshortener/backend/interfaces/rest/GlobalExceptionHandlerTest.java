package com.urlshortener.backend.interfaces.rest;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

public class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void handleMethodArgumentNotValid_shouldSortMessagesPerField_whenErrorsArriveUnsorted() {
        BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(new Object(), "registerRequest");

        bindingResult.addError(new FieldError("registerRequest", "password", "size must be between 8 and 2147483647"));
        bindingResult.addError(new FieldError("registerRequest", "password", "must not be blank"));

        ErrorResponse body = (ErrorResponse) handler.handleMethodArgumentNotValid(
                        new MethodArgumentNotValidException(null, bindingResult),
                        new HttpHeaders(),
                        HttpStatus.BAD_REQUEST,
                        null)
                .getBody();

        assertThat(body.getFields().get("password"))
                .containsExactly("must not be blank", "size must be between 8 and 2147483647");
    }

    @Test
    void handleMethodArgumentNotValid_shouldPutNullMessageLast_whenDefaultMessageIsNull() {
        BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(new Object(), "registerRequest");

        bindingResult.addError(new FieldError("registerRequest", "password", null));
        bindingResult.addError(new FieldError("registerRequest", "password", "must not be blank"));

        ErrorResponse body = (ErrorResponse) handler.handleMethodArgumentNotValid(
                        new MethodArgumentNotValidException(null, bindingResult),
                        new HttpHeaders(),
                        HttpStatus.BAD_REQUEST,
                        null)
                .getBody();

        assertThat(body.getFields().get("password")).containsExactly("must not be blank", null);
    }
}
