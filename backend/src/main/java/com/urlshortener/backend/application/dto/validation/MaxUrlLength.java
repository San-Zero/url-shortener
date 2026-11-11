package com.urlshortener.backend.application.dto.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = MaxUrlLengthValidator.class)
public @interface MaxUrlLength {

    int value();

    String message() default "originalUrl must not exceed {value} characters after percent-encoding";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
