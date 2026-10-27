package com.urlshortener.backend.application.dto.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = BcryptPasswordValidator.class)
public @interface BcryptPassword {

    String message() default
            "password must be at most 72 bytes in UTF-8 (e.g. 72 English letters or digits, or 24 Chinese characters)";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
