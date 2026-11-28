package com.dukaanvoice.controller;

import com.dukaanvoice.dto.LoginRequest;
import com.dukaanvoice.dto.RegisterRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class PasswordValidationTest {

    private static Validator validator;

    @BeforeAll
    static void setUpValidator() {
        ValidatorFactory factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @Test
    @DisplayName("Registration should accept valid strong password with letters, numbers, and symbols")
    void testAcceptsValidStrongPassword() {
        RegisterRequest req = new RegisterRequest(
                "ramesh@example.com",
                "Password@123",
                "Ramesh Kumar",
                "Kirana Store",
                "9876543210",
                "hi"
        );

        Set<ConstraintViolation<RegisterRequest>> violations = validator.validate(req);
        assertTrue(violations.isEmpty(), "Valid registration request should have no validation errors");
    }

    @Test
    @DisplayName("Registration should reject passwords shorter than 8 characters")
    void testRejectsShortPassword() {
        RegisterRequest req = new RegisterRequest(
                "ramesh@example.com",
                "Pass1!",
                "Ramesh Kumar",
                "Kirana Store",
                "9876543210",
                "hi"
        );

        Set<ConstraintViolation<RegisterRequest>> violations = validator.validate(req);
        assertFalse(violations.isEmpty(), "Password shorter than 8 characters should fail validation");
        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("password")));
    }

    @Test
    @DisplayName("Registration should reject passwords containing only letters without numbers or symbols")
    void testRejectsPasswordWithoutNumbersOrSymbols() {
        RegisterRequest req = new RegisterRequest(
                "ramesh@example.com",
                "abcdefghij",
                "Ramesh Kumar",
                "Kirana Store",
                "9876543210",
                "hi"
        );

        Set<ConstraintViolation<RegisterRequest>> violations = validator.validate(req);
        assertFalse(violations.isEmpty(), "Password without numbers or symbols should fail validation");
        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("password")));
    }

    @Test
    @DisplayName("Registration should reject passwords containing only numbers without letters")
    void testRejectsPasswordWithoutLetters() {
        RegisterRequest req = new RegisterRequest(
                "ramesh@example.com",
                "1234567890",
                "Ramesh Kumar",
                "Kirana Store",
                "9876543210",
                "hi"
        );

        Set<ConstraintViolation<RegisterRequest>> violations = validator.validate(req);
        assertFalse(violations.isEmpty(), "Password without letters should fail validation");
        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("password")));
    }

    @Test
    @DisplayName("LoginRequest should only validate non-blank password preserving backwards compatibility for legacy users")
    void testLoginBackwardsCompatibility() {
        LoginRequest loginReq = new LoginRequest("olduser@example.com", "legacy");
        Set<ConstraintViolation<LoginRequest>> violations = validator.validate(loginReq);
        assertTrue(violations.isEmpty(), "LoginRequest should not reject shorter existing legacy passwords");
    }
}
