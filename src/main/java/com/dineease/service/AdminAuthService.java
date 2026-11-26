package com.dineease.service;

import com.dineease.dto.AdminLoginRequest;
import com.dineease.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AdminAuthService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;

    public AdminAuthService(UserRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    public boolean authenticate(AdminLoginRequest request) {
        return users.findByUsernameIgnoreCase(request.username().trim())
                .map(user -> passwordEncoder.matches(request.password(), user.getPassword()))
                .orElse(false);
    }
}
