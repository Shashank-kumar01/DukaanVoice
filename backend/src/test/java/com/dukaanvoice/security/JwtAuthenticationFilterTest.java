package com.dukaanvoice.security;

import com.dukaanvoice.entity.User;
import io.jsonwebtoken.MalformedJwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JwtAuthenticationFilterTest {

    @Mock
    private JwtUtils jwtUtils;

    @Mock
    private CustomUserDetailsService userDetailsService;

    @Mock
    private FilterChain filterChain;

    private JwtAuthenticationFilter filter;

    @BeforeEach
    void setUp() {
        filter = new JwtAuthenticationFilter(jwtUtils, userDetailsService);
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Valid JWT populates SecurityContext with CustomUserDetails and continues chain")
    void testValidTokenSetsAuthentication() throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/customers");
        request.addHeader("Authorization", "Bearer valid.jwt.token");
        MockHttpServletResponse response = new MockHttpServletResponse();

        User user = new User("ramesh@example.com", "hash", "Ramesh Kumar", "Ramesh Kirana", "9876543210", "hi");
        user.setId(42L);
        CustomUserDetails userDetails = new CustomUserDetails(user);

        when(jwtUtils.validateToken("valid.jwt.token")).thenReturn(true);
        when(jwtUtils.getUsernameFromToken("valid.jwt.token")).thenReturn("ramesh@example.com");
        when(userDetailsService.loadUserByUsername("ramesh@example.com")).thenReturn(userDetails);

        filter.doFilterInternal(request, response, filterChain);

        verify(filterChain, times(1)).doFilter(request, response);

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(auth, "Authentication should be set in SecurityContext");
        assertTrue(auth.getPrincipal() instanceof CustomUserDetails, "Principal must be CustomUserDetails");
        CustomUserDetails principal = (CustomUserDetails) auth.getPrincipal();
        assertEquals(42L, principal.getId(), "User ID must match for tenant isolation");
        assertEquals("ramesh@example.com", principal.getUsername());
        assertTrue(auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_USER")));
    }

    @Test
    @DisplayName("Downstream exception from filterChain propagates directly without being caught by auth filter")
    void testDownstreamExceptionPropagatesDirectly() throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/voice/interpret");
        request.addHeader("Authorization", "Bearer valid.jwt.token");
        MockHttpServletResponse response = new MockHttpServletResponse();

        User user = new User("ramesh@example.com", "hash", "Ramesh Kumar", "Ramesh Kirana", "9876543210", "hi");
        user.setId(42L);
        CustomUserDetails userDetails = new CustomUserDetails(user);

        when(jwtUtils.validateToken("valid.jwt.token")).thenReturn(true);
        when(jwtUtils.getUsernameFromToken("valid.jwt.token")).thenReturn("ramesh@example.com");
        when(userDetailsService.loadUserByUsername("ramesh@example.com")).thenReturn(userDetails);

        // Simulate downstream controller/service throwing an application exception
        RuntimeException downstreamError = new RuntimeException("Downstream processing failure");
        doThrow(downstreamError).when(filterChain).doFilter(request, response);

        RuntimeException thrown = assertThrows(RuntimeException.class, () ->
                filter.doFilterInternal(request, response, filterChain)
        );

        assertSame(downstreamError, thrown, "Downstream exception must propagate directly");
        // Verify authentication was established prior to downstream invocation
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(auth, "Authentication context should not be wiped by filter catch block");
    }

    @Test
    @DisplayName("Expected invalid token exception does not authenticate and continues filter chain")
    void testExpectedInvalidTokenContinuesChainAnonymously() throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/public/info");
        request.addHeader("Authorization", "Bearer corrupted.token");
        MockHttpServletResponse response = new MockHttpServletResponse();

        when(jwtUtils.validateToken("corrupted.token")).thenThrow(new MalformedJwtException("Malformed token"));

        filter.doFilterInternal(request, response, filterChain);

        verify(filterChain, times(1)).doFilter(request, response);
        assertNull(SecurityContextHolder.getContext().getAuthentication(), "SecurityContext must remain unauthenticated");
    }

    @Test
    @DisplayName("Expected UsernameNotFoundException does not authenticate and continues chain")
    void testUsernameNotFoundExceptionContinuesChainAnonymously() throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/customers");
        request.addHeader("Authorization", "Bearer valid.token");
        MockHttpServletResponse response = new MockHttpServletResponse();

        when(jwtUtils.validateToken("valid.token")).thenReturn(true);
        when(jwtUtils.getUsernameFromToken("valid.token")).thenReturn("deleted@example.com");
        when(userDetailsService.loadUserByUsername("deleted@example.com")).thenThrow(new UsernameNotFoundException("User not found"));

        filter.doFilterInternal(request, response, filterChain);

        verify(filterChain, times(1)).doFilter(request, response);
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    @DisplayName("Unexpected database exception during user loading is NOT swallowed and propagates")
    void testUnexpectedDatabaseExceptionPropagates() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/customers");
        request.addHeader("Authorization", "Bearer valid.token");
        MockHttpServletResponse response = new MockHttpServletResponse();

        when(jwtUtils.validateToken("valid.token")).thenReturn(true);
        when(jwtUtils.getUsernameFromToken("valid.token")).thenReturn("ramesh@example.com");
        when(userDetailsService.loadUserByUsername("ramesh@example.com"))
                .thenThrow(new IllegalStateException("HikariPool connection timeout"));

        IllegalStateException thrown = assertThrows(IllegalStateException.class, () ->
                filter.doFilterInternal(request, response, filterChain)
        );

        assertEquals("HikariPool connection timeout", thrown.getMessage());
    }
}
