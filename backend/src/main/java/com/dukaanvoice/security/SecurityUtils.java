package com.dukaanvoice.security;

import com.dukaanvoice.entity.User;
import com.dukaanvoice.exception.ResourceNotFoundException;
import com.dukaanvoice.exception.UnauthorizedAccessException;
import com.dukaanvoice.repository.UserRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
public class SecurityUtils {

    private final UserRepository userRepository;

    public SecurityUtils(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public CustomUserDetails getCurrentUserDetails() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof CustomUserDetails userDetails)) {
            throw new UnauthorizedAccessException("Authentication required to perform this action.");
        }
        return userDetails;
    }

    public Long getCurrentUserId() {
        return getCurrentUserDetails().getId();
    }

    public User getCurrentUser() {
        Long userId = getCurrentUserId();
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found for ID: " + userId));
    }
}
