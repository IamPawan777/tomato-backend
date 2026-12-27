package com.tomato.tomato_backend.dto;

import com.tomato.tomato_backend.entity.Role;

public record AuthResponse(Long id, Role role, String token) {
}
