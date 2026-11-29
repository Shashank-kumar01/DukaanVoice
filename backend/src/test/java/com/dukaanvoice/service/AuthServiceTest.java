package com.dukaanvoice.service;

import com.dukaanvoice.dto.AuthResponse;
import com.dukaanvoice.dto.LoginRequest;
import com.dukaanvoice.dto.RegisterRequest;
import com.dukaanvoice.entity.Category;
import com.dukaanvoice.entity.User;
import com.dukaanvoice.exception.DuplicateResourceException;
import com.dukaanvoice.repository.CategoryRepository;
import com.dukaanvoice.repository.UserRepository;
import com.dukaanvoice.security.CustomUserDetails;
import com.dukaanvoice.security.JwtUtils;
import com.dukaanvoice.security.SecurityUtils;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private JwtUtils jwtUtils;

    @Mock
    private SecurityUtils securityUtils;

    @InjectMocks
    private AuthServiceImpl authService;

    @Test
    @DisplayName("Should successfully register a new shopkeeper user and hash password")
    void testRegisterSuccess() {
        RegisterRequest request = new RegisterRequest(
                "ramesh@example.com",
                "Password@123",
                "Ramesh Kumar",
                "Ramesh Kirana Store",
                "9876543210",
                "hi"
        );

        when(userRepository.existsByEmail("ramesh@example.com")).thenReturn(false);
        when(passwordEncoder.encode("Password@123")).thenReturn("$2a$10$encodedHash12345");

        User savedUser = new User("ramesh@example.com", "$2a$10$encodedHash12345", "Ramesh Kumar", "Ramesh Kirana Store", "9876543210", "hi");
        savedUser.setId(1L);

        when(userRepository.save(any(User.class))).thenReturn(savedUser);
        when(jwtUtils.generateToken(any(CustomUserDetails.class))).thenReturn("mock.jwt.token");
        when(jwtUtils.getExpirationMs()).thenReturn(86400000L);

        AuthResponse response = authService.register(request);

        assertNotNull(response);
        assertEquals("mock.jwt.token", response.getToken());
        assertEquals("ramesh@example.com", response.getUser().getEmail());
        assertEquals("Ramesh Kirana Store", response.getUser().getBusinessName());
        verify(passwordEncoder).encode("Password@123");
        verify(categoryRepository, atLeastOnce()).save(any(Category.class));
    }

    @Test
    @DisplayName("Should reject registration with duplicate email")
    void testRegisterDuplicateEmail() {
        RegisterRequest request = new RegisterRequest(
                "existing@example.com",
                "Password@123",
                "Existing Shop",
                "Shop",
                "9876543210",
                "en"
        );

        when(userRepository.existsByEmail("existing@example.com")).thenReturn(true);

        assertThrows(DuplicateResourceException.class, () -> authService.register(request));
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    @DisplayName("Should login successfully with valid credentials")
    void testLoginSuccess() {
        LoginRequest request = new LoginRequest("ramesh@example.com", "Password@123");

        User user = new User("ramesh@example.com", "$2a$10$hash", "Ramesh Kumar", "Ramesh Kirana", "9876543210", "en");
        user.setId(1L);

        when(userRepository.existsByEmail("ramesh@example.com")).thenReturn(true);

        CustomUserDetails userDetails = new CustomUserDetails(user);
        Authentication authentication = mock(Authentication.class);
        when(authentication.getPrincipal()).thenReturn(userDetails);

        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class))).thenReturn(authentication);
        when(jwtUtils.generateToken(userDetails)).thenReturn("login.jwt.token");
        when(jwtUtils.getExpirationMs()).thenReturn(86400000L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        AuthResponse response = authService.login(request);

        assertNotNull(response);
        assertEquals("login.jwt.token", response.getToken());
        assertEquals("ramesh@example.com", response.getUser().getEmail());
    }

    @Test
    @DisplayName("Should return account-not-found when email is not registered")
    void testLoginUnknownEmailReturnsAccountNotFound() {
        LoginRequest request = new LoginRequest("unknown@example.com", "Password@123");

        when(userRepository.existsByEmail("unknown@example.com")).thenReturn(false);

        com.dukaanvoice.exception.ResourceNotFoundException ex = assertThrows(
                com.dukaanvoice.exception.ResourceNotFoundException.class,
                () -> authService.login(request)
        );

        assertTrue(ex.getMessage().contains("No account found with this email"));
        verify(authenticationManager, never()).authenticate(any());
    }

    @Test
    @DisplayName("Should return incorrect-password when registered user supplies wrong password")
    void testLoginIncorrectPassword() {
        LoginRequest request = new LoginRequest("ramesh@example.com", "WrongPassword@123");

        when(userRepository.existsByEmail("ramesh@example.com")).thenReturn(true);
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenThrow(new org.springframework.security.authentication.BadCredentialsException("Bad credentials"));

        assertThrows(
                org.springframework.security.authentication.BadCredentialsException.class,
                () -> authService.login(request)
        );

        verify(authenticationManager).authenticate(any(UsernamePasswordAuthenticationToken.class));
    }

    @Test
    @DisplayName("Should successfully authenticate demo credentials (ramesh.kirana@example.com)")
    void testDemoCredentialsLoginSuccess() {
        LoginRequest request = new LoginRequest("ramesh.kirana@example.com", "Password@123");

        User demoUser = new User("ramesh.kirana@example.com", "$2a$10$encodedHash", "Ramesh Kumar", "Ramesh Kirana Store", "+91 98765 43210", "hi");
        demoUser.setId(1L);

        when(userRepository.existsByEmail("ramesh.kirana@example.com")).thenReturn(true);

        CustomUserDetails userDetails = new CustomUserDetails(demoUser);
        Authentication authentication = mock(Authentication.class);
        when(authentication.getPrincipal()).thenReturn(userDetails);

        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class))).thenReturn(authentication);
        when(jwtUtils.generateToken(userDetails)).thenReturn("demo.jwt.token");
        when(jwtUtils.getExpirationMs()).thenReturn(86400000L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(demoUser));

        AuthResponse response = authService.login(request);

        assertNotNull(response);
        assertEquals("demo.jwt.token", response.getToken());
        assertEquals("ramesh.kirana@example.com", response.getUser().getEmail());
        assertEquals("Ramesh Kirana Store", response.getUser().getBusinessName());
    }
}
