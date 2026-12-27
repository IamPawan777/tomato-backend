package com.tomato.tomato_backend.service;

import com.tomato.tomato_backend.dto.AuthResponse;
import com.tomato.tomato_backend.dto.LoginRequest;
import com.tomato.tomato_backend.dto.RegisterRequest;

public interface AuthService {

    AuthResponse register(RegisterRequest request);

    AuthResponse login(LoginRequest request);
}
