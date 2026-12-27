package com.tomato.tomato_backend.security;

import com.tomato.tomato_backend.entity.User;

public interface JwtService {

    String createToken(User user);
}
