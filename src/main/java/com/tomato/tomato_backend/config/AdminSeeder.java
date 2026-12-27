package com.tomato.tomato_backend.config;

import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.tomato.tomato_backend.entity.Role;
import com.tomato.tomato_backend.entity.User;
import com.tomato.tomato_backend.repository.UserRepository;

/** Creates the admin from ADMIN_EMAIL / ADMIN_PASSWORD on startup, if they are set. */
@Component
public class AdminSeeder implements ApplicationRunner {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String password;

    public AdminSeeder(UserRepository users, PasswordEncoder passwordEncoder,
            @Value("${app.admin.email}") String email, @Value("${app.admin.password}") String password) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.email = email.toLowerCase(Locale.ROOT);
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!email.isBlank() && !password.isBlank() && !users.existsByEmail(email)) {
            users.save(new User("Admin", email, passwordEncoder.encode(password), Role.ADMIN));
        }
    }
}
