package com.urlshortener.backend.application.dto.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = MaxYearsFromNowValidator.class)
public @interface MaxYearsFromNow {
    int value();

    String message() default "expiresAt must be at most {value} year(s) from now";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
