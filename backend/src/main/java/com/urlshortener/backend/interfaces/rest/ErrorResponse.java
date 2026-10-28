package com.urlshortener.backend.interfaces.rest;

import java.util.List;
import java.util.Map;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class ErrorResponse {

    private int status;
    private String error;
    private String message;
    private Map<String, List<String>> fields;
}
