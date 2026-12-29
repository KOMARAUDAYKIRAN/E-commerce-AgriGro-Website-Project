package com.agriBazaar.backend.services;

import com.agriBazaar.backend.config.AuthUtil;
import com.agriBazaar.backend.dto.*;
import com.agriBazaar.backend.entities.User;
import com.agriBazaar.backend.repositories.UserRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final AuthUtil authUtil;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private String dummyPasswordHash;

    @PostConstruct
    void initializeDummyHash() {
        dummyPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    public SignupResponseDto signup(SignupRequestDto request) {
        String username = request.getUsername().trim();
        String email = request.getEmail().trim();
        String password = request.getPassword();
        if (username.length() < 3 || username.chars().anyMatch(Character::isISOControl)
                || password.isBlank() || password.length() < 12
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Invalid registration");
        }
        if (userRepository.findByUsername(username).isPresent() || userRepository.findByEmail(email).isPresent()) {
            throw new IllegalArgumentException("Registration failed");
        }
        User user = User.builder().username(username).email(email)
                .password(passwordEncoder.encode(password)).role("BUYER").build();
        try {
            user = userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            throw new IllegalArgumentException("Registration failed");
        }
        return new SignupResponseDto(user.getId(), user.getUsername());
    }

    public LoginResponseDto login(LoginRequestDto request, boolean adminHostAllowed) {
        String password = request.getPassword();
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Invalid credentials");
        }
        User user = userRepository.findByUsername(request.getUsername().trim()).orElse(null);
        // Do password verification even for unknown/blocked accounts; always return the same failure.
        String hash = user == null ? dummyPasswordHash : user.getPassword();
        boolean valid = passwordEncoder.matches(password, hash);
        if (user == null || user.isBlocked() || !valid
                || ("ADMIN".equalsIgnoreCase(user.getRole()) && !adminHostAllowed)) {
            throw new IllegalArgumentException("Invalid credentials");
        }
        return new LoginResponseDto(user.getId(), user.getUsername(), authUtil.accessToken(user));
    }
}
