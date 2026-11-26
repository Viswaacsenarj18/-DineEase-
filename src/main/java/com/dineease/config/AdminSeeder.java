package com.dineease.config;

import com.dineease.model.User;
import com.dineease.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class AdminSeeder implements CommandLineRunner {

    private static final String PREVIOUS_DEFAULT_PASSWORD = "Admin@123";

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final String username;
    private final String email;
    private final String password;

    public AdminSeeder(UserRepository users, PasswordEncoder passwordEncoder,
                       @Value("${dineease.admin.username:admin}") String username,
                       @Value("${dineease.admin.email:admin@dineease.com}") String email,
                       @Value("${dineease.admin.password:admin@123}") String password) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.username = username;
        this.email = email;
        this.password = password;
    }

    @Override
    public void run(String... args) {
        if (username.isBlank() || email.isBlank() || password.isBlank()) {
            throw new IllegalStateException("Default admin username, email and password must not be blank");
        }

        String normalizedUsername = username.trim();
        var existingAdmin = users.findByUsernameIgnoreCase(normalizedUsername);
        if (existingAdmin.isPresent()) {
            User admin = existingAdmin.get();
            if (passwordEncoder.matches(PREVIOUS_DEFAULT_PASSWORD, admin.getPassword())) {
                admin.setPassword(passwordEncoder.encode(password));
                users.save(admin);
            }
            return;
        }

        User admin = new User();
        admin.setUsername(normalizedUsername);
        admin.setEmail(email.trim().toLowerCase(java.util.Locale.ROOT));
        admin.setPassword(passwordEncoder.encode(password));
        admin.setRole("ADMIN");
        users.save(admin);
    }
}
