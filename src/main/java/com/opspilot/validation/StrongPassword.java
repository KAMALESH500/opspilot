package com.opspilot.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.*;

/** Password must be 8-100 chars with at least one upper-case letter, one lower-case letter and one digit. */
@Documented
@Constraint(validatedBy = StrongPasswordValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface StrongPassword {
    String message() default "Password must be 8-100 characters and contain upper-case, lower-case and a digit";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
