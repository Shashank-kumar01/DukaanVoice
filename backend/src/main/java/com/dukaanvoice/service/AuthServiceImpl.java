package com.dukaanvoice.service;

import com.dukaanvoice.dto.AuthResponse;
import com.dukaanvoice.dto.LoginRequest;
import com.dukaanvoice.dto.RegisterRequest;
import com.dukaanvoice.dto.UserResponse;
import com.dukaanvoice.entity.Category;
import com.dukaanvoice.entity.User;
import com.dukaanvoice.exception.DuplicateResourceException;
import com.dukaanvoice.repository.CategoryRepository;
import com.dukaanvoice.repository.UserRepository;
import com.dukaanvoice.security.CustomUserDetails;
import com.dukaanvoice.security.JwtUtils;
import com.dukaanvoice.security.SecurityUtils;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;

@Service
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtUtils jwtUtils;
    private final SecurityUtils securityUtils;

    public AuthServiceImpl(UserRepository userRepository,
                           CategoryRepository categoryRepository,
                           PasswordEncoder passwordEncoder,
                           AuthenticationManager authenticationManager,
                           JwtUtils jwtUtils,
                           SecurityUtils securityUtils) {
        this.userRepository = userRepository;
        this.categoryRepository = categoryRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtUtils = jwtUtils;
        this.securityUtils = securityUtils;
    }

    @Override
    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String normalizedEmail = request.getEmail().trim().toLowerCase();
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new DuplicateResourceException("An account with email " + normalizedEmail + " already exists.");
        }

        User user = new User(
                normalizedEmail,
                passwordEncoder.encode(request.getPassword()),
                request.getFullName().trim(),
                request.getBusinessName().trim(),
                request.getPhoneNumber() != null ? request.getPhoneNumber().trim() : null,
                request.getPreferredLanguage() != null ? request.getPreferredLanguage().trim() : "en"
        );

        User savedUser = userRepository.save(user);

        // Populate default starter categories for new shopkeeper
        seedDefaultCategoriesForUser(savedUser);

        CustomUserDetails userDetails = new CustomUserDetails(savedUser);
        String token = jwtUtils.generateToken(userDetails);

        return new AuthResponse(token, jwtUtils.getExpirationMs(), mapToUserResponse(savedUser));
    }

    @Override
    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = request.getEmail().trim().toLowerCase();

        if (!userRepository.existsByEmail(normalizedEmail)) {
            throw new com.dukaanvoice.exception.ResourceNotFoundException("No account found with this email. Please check your email or register.");
        }

        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(normalizedEmail, request.getPassword())
        );

        CustomUserDetails userDetails = (CustomUserDetails) authentication.getPrincipal();
        String token = jwtUtils.generateToken(userDetails);

        User user = userRepository.findById(userDetails.getId())
                .orElseThrow(() -> new IllegalStateException("Authenticated user not found."));

        return new AuthResponse(token, jwtUtils.getExpirationMs(), mapToUserResponse(user));
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getCurrentUserProfile() {
        User user = securityUtils.getCurrentUser();
        return mapToUserResponse(user);
    }

    private void seedDefaultCategoriesForUser(User user) {
        List<String> defaultNames = Arrays.asList(
                "Wholesale Stock / Maal",
                "Shop Rent / Kiraya",
                "Electricity & Utilities",
                "Tea & Refreshments / Chai Paani",
                "Packaging & Bags"
        );
        for (String name : defaultNames) {
            categoryRepository.save(new Category(user, name, "EXPENSE"));
        }
    }

    private UserResponse mapToUserResponse(User user) {
        return new UserResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getBusinessName(),
                user.getPhoneNumber(),
                user.getPreferredLanguage(),
                user.getCreatedAt()
        );
    }
}
