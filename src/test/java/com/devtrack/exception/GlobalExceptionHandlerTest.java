package com.devtrack.exception;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class GlobalExceptionHandlerTest {
    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void mapsDuplicateEmailToEmailField() {
        var result = handler.handleEmailExists(
                new EmailAlreadyExistsException("Email is already registered: john@gmail.com"));

        assertEquals(Map.of("email", "Email is already registered: john@gmail.com"), result);
    }

    @Test
    void mapsValidationErrorsByField() {
        BeanPropertyBindingResult binding = new BeanPropertyBindingResult(new Object(), "request");
        binding.addError(new FieldError("request", "email", "Must be a valid email address"));
        binding.addError(new FieldError("request", "password", "Password must be at least 8 characters"));
        MethodArgumentNotValidException exception = new MethodArgumentNotValidException(null, binding);

        Map<String, String> result = handler.validateRequest(exception);

        assertEquals("Must be a valid email address", result.get("email"));
        assertEquals("Password must be at least 8 characters", result.get("password"));
        assertEquals(2, result.size());
    }

    @Test
    void mapsUnknownUsernameToUnauthorizedEmailError() {
        Map<String, String> result = handler.handleUsernameNotFound(
                new UsernameNotFoundException("No account found"));

        assertEquals(Map.of("email", "No account found"), result);
    }

    @Test
    void mapsAuthenticationFailureToGenericUnauthorizedError() {
        Map<String, String> result = handler.handleAuthenticationFailure(
                new BadCredentialsException("Internal authentication detail"));

        assertEquals(Map.of("error", "Invalid email or password"), result);
        assertFalse(result.toString().contains("Internal authentication detail"));
    }
}
