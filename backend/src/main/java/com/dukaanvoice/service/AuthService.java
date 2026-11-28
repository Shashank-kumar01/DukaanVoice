package com.dukaanvoice.service;

import com.dukaanvoice.dto.AuthResponse;
import com.dukaanvoice.dto.LoginRequest;
import com.dukaanvoice.dto.RegisterRequest;
import com.dukaanvoice.dto.UserResponse;

public interface AuthService {
    AuthResponse register(RegisterRequest request);
    AuthResponse login(LoginRequest request);
    UserResponse getCurrentUserProfile();
}
