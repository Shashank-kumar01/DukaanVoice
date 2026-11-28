package com.dukaanvoice.security;

import com.dukaanvoice.dto.ApiErrorResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * In-memory rate limiting filter protecting sensitive endpoints:
 * - POST /api/auth/login: 10 requests / minute per client IP (prevents credential stuffing).
 * - POST /api/auth/register: 5 requests / minute per client IP (prevents account generation spam).
 * - POST /api/voice/interpret: 30 requests / minute per user/IP (prevents Gemini API quota exhaustion).
 *
 * NOTE ON DEPLOYMENT ARCHITECTURE:
 * This rate limiter is implemented in-memory using concurrent token buckets.
 * - Single-instance deployments (standard for DukaanVoice monolith): provides instant, robust
 *   protection with zero external dependencies (no Redis required).
 * - Multi-instance / clustered deployments: limits are enforced on a per-node basis.
 *   For strict cluster-wide rate limiting across horizontal replicas, a distributed store
 *   (e.g., Redis via Spring Data Redis or Bucket4j-Redis) should replace this filter.
 */
@Component
public class RateLimitingFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(RateLimitingFilter.class);

    private final RateLimiter loginRateLimiter;
    private final RateLimiter registerRateLimiter;
    private final RateLimiter voiceRateLimiter;
    private final ObjectMapper objectMapper;

    public RateLimitingFilter() {
        this(new ObjectMapper().findAndRegisterModules());
    }

    @org.springframework.beans.factory.annotation.Autowired
    public RateLimitingFilter(ObjectMapper objectMapper) {
        // 10 attempts burst, refills at 10 tokens / 60 seconds (1 token per 6 seconds)
        this.loginRateLimiter = new RateLimiter(10, 10.0 / 60.0);
        // 5 attempts burst, refills at 5 tokens / 60 seconds (1 token per 12 seconds)
        this.registerRateLimiter = new RateLimiter(5, 5.0 / 60.0);
        // 30 requests burst, refills at 30 tokens / 60 seconds (1 token per 2 seconds)
        this.voiceRateLimiter = new RateLimiter(30, 30.0 / 60.0);
        if (objectMapper != null) {
            this.objectMapper = objectMapper;
        } else {
            ObjectMapper mapper = new ObjectMapper();
            mapper.findAndRegisterModules();
            this.objectMapper = mapper;
        }
    }

    public RateLimitingFilter(RateLimiter loginRateLimiter,
                              RateLimiter registerRateLimiter,
                              RateLimiter voiceRateLimiter,
                              ObjectMapper objectMapper) {
        this.loginRateLimiter = loginRateLimiter;
        this.registerRateLimiter = registerRateLimiter;
        this.voiceRateLimiter = voiceRateLimiter;
        if (objectMapper != null) {
            this.objectMapper = objectMapper;
        } else {
            ObjectMapper mapper = new ObjectMapper();
            mapper.findAndRegisterModules();
            this.objectMapper = mapper;
        }
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String uri = request.getRequestURI();
        String method = request.getMethod();

        if ("POST".equalsIgnoreCase(method)) {
            if (uri.endsWith("/api/auth/login")) {
                String clientIp = extractClientIp(request);
                if (!loginRateLimiter.tryAcquire(clientIp)) {
                    log.warn("Rate limit exceeded for login attempts from IP: {}", clientIp);
                    sendRateLimitExceededResponse(request, response, "Too many login attempts. Please try again in a few moments.");
                    return;
                }
            } else if (uri.endsWith("/api/auth/register")) {
                String clientIp = extractClientIp(request);
                if (!registerRateLimiter.tryAcquire(clientIp)) {
                    log.warn("Rate limit exceeded for registration attempts from IP: {}", clientIp);
                    sendRateLimitExceededResponse(request, response, "Too many registration attempts. Please try again later.");
                    return;
                }
            } else if (uri.endsWith("/api/voice/interpret")) {
                String rateKey = extractVoiceRateKey(request);
                if (!voiceRateLimiter.tryAcquire(rateKey)) {
                    log.warn("Rate limit exceeded for voice interpret commands from key: {}", rateKey);
                    sendRateLimitExceededResponse(request, response, "Voice request rate limit exceeded. Please wait a moment before sending more commands.");
                    return;
                }
            }
        }

        filterChain.doFilter(request, response);
    }

    public String extractClientIp(HttpServletRequest request) {
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (StringUtils.hasText(xForwardedFor)) {
            // First IP in X-Forwarded-For is the originating client IP
            return xForwardedFor.split(",")[0].trim();
        }
        String xRealIp = request.getHeader("X-Real-IP");
        if (StringUtils.hasText(xRealIp)) {
            return xRealIp.trim();
        }
        return request.getRemoteAddr();
    }

    public String extractVoiceRateKey(HttpServletRequest request) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof CustomUserDetails userDetails) {
            return "user:" + userDetails.getId();
        }
        return "ip:" + extractClientIp(request);
    }

    private void sendRateLimitExceededResponse(HttpServletRequest request,
                                               HttpServletResponse response,
                                               String message) throws IOException {
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Retry-After", "60");

        ApiErrorResponse error = new ApiErrorResponse(
                HttpStatus.TOO_MANY_REQUESTS.value(),
                "Too Many Requests",
                message,
                request.getRequestURI()
        );

        response.getWriter().write(objectMapper.writeValueAsString(error));
    }

    public RateLimiter getLoginRateLimiter() {
        return loginRateLimiter;
    }

    public RateLimiter getRegisterRateLimiter() {
        return registerRateLimiter;
    }

    public RateLimiter getVoiceRateLimiter() {
        return voiceRateLimiter;
    }
}
