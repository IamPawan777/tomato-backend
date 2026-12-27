package com.tomato.tomato_backend.security;

import org.springframework.security.oauth2.jwt.Jwt;

import com.tomato.tomato_backend.entity.Role;

/** The logged-in user, read from the token. */
public record CurrentUser(Long id, Role role) {

    public static CurrentUser from(Jwt jwt) {
        return new CurrentUser(Long.valueOf(jwt.getSubject()), Role.valueOf(jwt.getClaimAsString("role")));
    }
}
