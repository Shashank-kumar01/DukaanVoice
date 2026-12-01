package com.dukaanvoice.security;

import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final Logger log =
            LoggerFactory.getLogger(JwtAuthenticationFilter.class);

    private final JwtUtils jwtUtils;
    private final CustomUserDetailsService userDetailsService;

    public JwtAuthenticationFilter(
            JwtUtils jwtUtils,
            CustomUserDetailsService userDetailsService) {
        this.jwtUtils = jwtUtils;
        this.userDetailsService = userDetailsService;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {

        String token = parseJwt(request);
        String uri = request.getRequestURI();

        if (token != null) {
            try {
                if (jwtUtils.validateToken(token)) {
                    String username = jwtUtils.getUsernameFromToken(token);

                    UserDetails userDetails =
                            userDetailsService.loadUserByUsername(username);

                    if (userDetails != null && userDetails.isEnabled()
                            && userDetails.isAccountNonLocked()
                            && userDetails.isAccountNonExpired()
                            && userDetails.isCredentialsNonExpired()) {

                        UsernamePasswordAuthenticationToken authentication =
                                new UsernamePasswordAuthenticationToken(
                                        userDetails,
                                        null,
                                        userDetails.getAuthorities()
                                );

                        authentication.setDetails(
                                new WebAuthenticationDetailsSource()
                                        .buildDetails(request)
                        );

                        SecurityContextHolder.getContext()
                                .setAuthentication(authentication);

                        log.debug("JWT authenticated: {} {}",
                                request.getMethod(), uri);
                    } else {
                        log.warn("User account status invalid: {} {}", username, uri);
                    }
                } else {
                    log.warn("JWT validation failed: {} {}", request.getMethod(), uri);
                }
            } catch (JwtException | IllegalArgumentException ex) {
                // Expected token parsing / format validation failures
                log.warn("Invalid JWT token on {} {}: {}", request.getMethod(), uri, ex.getMessage());
            } catch (UsernameNotFoundException ex) {
                // Expected when a validly signed token contains a subject that no longer exists in DB
                log.warn("User not found from JWT token on {} {}: {}", request.getMethod(), uri, ex.getMessage());
            }
            // Unexpected database/infrastructure exceptions (DataAccessException, etc.)
            // are NOT caught here and propagate naturally to be handled as HTTP 500 errors.
        }

        // Continue the filter chain strictly OUTSIDE the authentication try-catch block
        filterChain.doFilter(request, response);
    }

    private String parseJwt(HttpServletRequest request) {
        String headerAuth = request.getHeader("Authorization");

        if (StringUtils.hasText(headerAuth)
                && headerAuth.startsWith("Bearer ")) {
            return headerAuth.substring(7).trim();
        }

        return null;
    }
}
