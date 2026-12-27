package com.tripmint.alert;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Documented
@Constraint(validatedBy = SavedSearchRequestValidator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidSavedSearchRequest {

	String message() default "Invalid saved search request";

	Class<?>[] groups() default {};

	Class<? extends Payload>[] payload() default {};
}
