package com.urlshortener.backend.interfaces.rest;

import io.swagger.v3.oas.annotations.media.Schema;
import java.net.URI;
import java.util.List;

@Schema(name = "ValidationProblem")
record ValidationProblemSchema(
        URI type,
        String title,
        int status,
        String detail,
        URI instance,

        @Schema(description = "只在 type 為 /problems/validation-error 時出現")
        List<FieldViolation> errors) {

    @Schema(name = "FieldViolation")
    record FieldViolation(String field, String detail) {}
}
