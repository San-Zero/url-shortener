package com.urlshortener.backend.application.dto;

import com.urlshortener.backend.application.dto.validation.MaxUrlLength;
import com.urlshortener.backend.application.dto.validation.MaxYearsFromNow;
import com.urlshortener.backend.application.dto.validation.SafeUrl;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.ZonedDateTime;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;

@Getter
@NoArgsConstructor
@AllArgsConstructor
public class CreateUrlRequest {

    @NotBlank(message = "originalUrl must not be blank")
    @SafeUrl
    @MaxUrlLength(2048)
    private String originalUrl;

    @Size(max = 50, message = "customAlias must not exceed 50 characters")
    @Pattern(
            regexp = "^[a-zA-Z0-9_-]+$",
            message = "customAlias can only contain alphanumeric characters, hyphens, and underscores")
    private String customAlias;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    @MaxYearsFromNow(1)
    @Future(message = "expiresAt must be a future date and time")
    private ZonedDateTime expiresAt;
}
