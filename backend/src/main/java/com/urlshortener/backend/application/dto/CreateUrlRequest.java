package com.urlshortener.backend.application.dto;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.ZonedDateTime;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.validator.constraints.URL;
import org.springframework.format.annotation.DateTimeFormat;

@Getter
@NoArgsConstructor
@AllArgsConstructor
public class CreateUrlRequest {

    @NotBlank(message = "originalUrl must not be blank")
    @URL(message = "originalUrl must be a valid URL")
    private String originalUrl;

    @Size(max = 50, message = "customAlias must not exceed 50 characters")
    @Pattern(
            regexp = "^[a-zA-Z0-9_-]+$",
            message = "customAlias can only contain alphanumeric characters, hyphens, and underscores")
    private String customAlias;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    @Future(message = "expiresAt must be a future date and time")
    private ZonedDateTime expiresAt;
}
