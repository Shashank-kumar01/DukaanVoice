package com.dukaanvoice.security;

import com.dukaanvoice.entity.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class JwtUtilsSecurityTest {

    private static final String STRONG_SECRET = "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970";

    @Test
    @DisplayName("Should reject startup when JWT secret is null")
    void testRejectsNullSecret() {
        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                new JwtUtils(null, 3600000L)
        );
        assertTrue(ex.getMessage().contains("Missing required JWT secret"));
    }

    @Test
    @DisplayName("Should reject startup when JWT secret is empty or whitespace")
    void testRejectsEmptySecret() {
        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                new JwtUtils("   ", 3600000L)
        );
        assertTrue(ex.getMessage().contains("Missing required JWT secret"));
    }

    @Test
    @DisplayName("Should reject startup when JWT secret is shorter than 32 characters (256 bits)")
    void testRejectsWeakSecret() {
        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                new JwtUtils("short-secret-123", 3600000L)
        );
        assertTrue(ex.getMessage().contains("too weak"));
        assertTrue(ex.getMessage().contains("Minimum 32 characters"));
    }

    @Test
    @DisplayName("Should initialize and correctly sign and validate tokens with a strong secret")
    void testAcceptsStrongSecretAndValidatesToken() {
        JwtUtils jwtUtils = new JwtUtils(STRONG_SECRET, 3600000L);
        assertNotNull(jwtUtils);

        User user = new User("ramesh@example.com", "hash", "Ramesh Kumar", "Ramesh Kirana", "9876543210", "hi");
        user.setId(10L);
        CustomUserDetails userDetails = new CustomUserDetails(user);

        String token = jwtUtils.generateToken(userDetails);
        assertNotNull(token);
        assertTrue(token.split("\\.").length == 3);

        assertTrue(jwtUtils.validateToken(token));
        assertEquals("ramesh@example.com", jwtUtils.getUsernameFromToken(token));
    }

    @Test
    @DisplayName("Should reject invalid or tampered JWT token")
    void testRejectsTamperedToken() {
        JwtUtils jwtUtils = new JwtUtils(STRONG_SECRET, 3600000L);
        User user = new User("ramesh@example.com", "hash", "Ramesh Kumar", "Ramesh Kirana", "9876543210", "hi");
        user.setId(10L);
        CustomUserDetails userDetails = new CustomUserDetails(user);

        String token = jwtUtils.generateToken(userDetails);
        String tamperedToken = token.substring(0, token.length() - 5) + "abcde";

        assertFalse(jwtUtils.validateToken(tamperedToken));
    }
}
