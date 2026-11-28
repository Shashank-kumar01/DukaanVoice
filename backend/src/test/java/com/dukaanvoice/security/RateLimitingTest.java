package com.dukaanvoice.security;

import com.dukaanvoice.dto.ApiErrorResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

class RateLimitingTest {

    private RateLimiter rateLimiter;
    private RateLimitingFilter rateLimitingFilter;
    private ObjectMapper objectMapper;
    private TestFilterChain filterChain;

    static class TestFilterChain implements FilterChain {
        int callCount = 0;

        @Override
        public void doFilter(ServletRequest request, ServletResponse response) {
            callCount++;
        }
    }

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.findAndRegisterModules();
        rateLimitingFilter = new RateLimitingFilter(objectMapper);
        filterChain = new TestFilterChain();
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("TokenBucket should allow requests up to capacity and reject subsequent requests")
    void testTokenBucketBurstAndReject() {
        // Capacity: 3, Refill: 1 token per second
        rateLimiter = new RateLimiter(3, 1.0);
        long t0 = 1000000L;

        assertTrue(rateLimiter.tryAcquire("test-key", t0));
        assertTrue(rateLimiter.tryAcquire("test-key", t0));
        assertTrue(rateLimiter.tryAcquire("test-key", t0));
        assertFalse(rateLimiter.tryAcquire("test-key", t0), "Should reject 4th request when capacity is 3");

        // After 1 second (1 token replenished)
        long t1 = t0 + 1000L;
        assertTrue(rateLimiter.tryAcquire("test-key", t1), "Should allow 1 request after 1 second refill");
        assertFalse(rateLimiter.tryAcquire("test-key", t1), "Should reject next request as token was consumed");
    }

    @Test
    @DisplayName("Filter should allow login requests under limit and block with 429 when limit exceeded")
    void testLoginRateLimitExceeded() throws ServletException, IOException {
        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/auth/login");
        req.setRemoteAddr("192.168.1.100");

        // Login limit is 10 requests / min. Send 10 allowed requests.
        for (int i = 0; i < 10; i++) {
            MockHttpServletResponse res = new MockHttpServletResponse();
            rateLimitingFilter.doFilter(req, res, filterChain);
            assertEquals(200, res.getStatus());
        }
        assertEquals(10, filterChain.callCount);

        // 11th request should be blocked with 429
        MockHttpServletResponse resBlocked = new MockHttpServletResponse();
        rateLimitingFilter.doFilter(req, resBlocked, filterChain);

        assertEquals(429, resBlocked.getStatus());
        assertEquals("60", resBlocked.getHeader("Retry-After"));
        ApiErrorResponse err = objectMapper.readValue(resBlocked.getContentAsString(), ApiErrorResponse.class);
        assertEquals(429, err.getStatus());
        assertTrue(err.getMessage().contains("Too many login attempts"));

        // Chain should NOT have been called for 11th request
        assertEquals(10, filterChain.callCount);
    }

    @Test
    @DisplayName("Filter should allow registration requests under limit and block with 429 when limit exceeded")
    void testRegisterRateLimitExceeded() throws ServletException, IOException {
        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/auth/register");
        req.setRemoteAddr("10.0.0.5");

        // Register limit is 5 requests / min
        for (int i = 0; i < 5; i++) {
            MockHttpServletResponse res = new MockHttpServletResponse();
            rateLimitingFilter.doFilter(req, res, filterChain);
            assertEquals(200, res.getStatus());
        }
        assertEquals(5, filterChain.callCount);

        // 6th request blocked
        MockHttpServletResponse resBlocked = new MockHttpServletResponse();
        rateLimitingFilter.doFilter(req, resBlocked, filterChain);

        assertEquals(429, resBlocked.getStatus());
        ApiErrorResponse err = objectMapper.readValue(resBlocked.getContentAsString(), ApiErrorResponse.class);
        assertEquals(429, err.getStatus());
        assertTrue(err.getMessage().contains("Too many registration attempts"));
        assertEquals(5, filterChain.callCount);
    }

    @Test
    @DisplayName("Filter should rate limit voice requests by authenticated user ID")
    void testVoiceRateLimitExceeded() throws ServletException, IOException {
        com.dukaanvoice.entity.User user = new com.dukaanvoice.entity.User("shop@example.com", "pass", "Ramesh", "Store", "999", "hi");
        user.setId(42L);
        CustomUserDetails userDetails = new CustomUserDetails(user);

        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);

        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/voice/interpret");

        // Voice limit is 30 requests / min
        for (int i = 0; i < 30; i++) {
            MockHttpServletResponse res = new MockHttpServletResponse();
            rateLimitingFilter.doFilter(req, res, filterChain);
            assertEquals(200, res.getStatus());
        }
        assertEquals(30, filterChain.callCount);

        // 31st request blocked
        MockHttpServletResponse resBlocked = new MockHttpServletResponse();
        rateLimitingFilter.doFilter(req, resBlocked, filterChain);

        assertEquals(429, resBlocked.getStatus());
        ApiErrorResponse err = objectMapper.readValue(resBlocked.getContentAsString(), ApiErrorResponse.class);
        assertEquals(429, err.getStatus());
        assertTrue(err.getMessage().contains("Voice request rate limit exceeded"));
        assertEquals(30, filterChain.callCount);
    }

    @Test
    @DisplayName("Different client IPs should have separate rate limiting quotas")
    void testIndependentIpQuotas() throws ServletException, IOException {
        MockHttpServletRequest req1 = new MockHttpServletRequest("POST", "/api/auth/login");
        req1.setRemoteAddr("1.1.1.1");

        MockHttpServletRequest req2 = new MockHttpServletRequest("POST", "/api/auth/login");
        req2.setRemoteAddr("2.2.2.2");

        // Exhaust IP 1
        for (int i = 0; i < 10; i++) {
            rateLimitingFilter.doFilter(req1, new MockHttpServletResponse(), filterChain);
        }
        MockHttpServletResponse res1Blocked = new MockHttpServletResponse();
        rateLimitingFilter.doFilter(req1, res1Blocked, filterChain);
        assertEquals(429, res1Blocked.getStatus());

        // IP 2 should still be allowed
        MockHttpServletResponse res2Allowed = new MockHttpServletResponse();
        rateLimitingFilter.doFilter(req2, res2Allowed, filterChain);
        assertEquals(200, res2Allowed.getStatus());
    }

    @Test
    @DisplayName("Should extract real client IP from X-Forwarded-For header when behind a proxy")
    void testExtractClientIpFromHeader() {
        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/auth/login");
        req.addHeader("X-Forwarded-For", "203.0.113.195, 70.41.3.18, 150.172.238.178");

        assertEquals("203.0.113.195", rateLimitingFilter.extractClientIp(req));
    }
}
