package com.agriBazaar.backend.services;

import com.agriBazaar.backend.dto.*;
import com.agriBazaar.backend.entities.User;
import com.agriBazaar.backend.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class UserService {
    private final UserRepository userRepository;
    private final BCryptPasswordEncoder passwordEncoder;

    @Transactional
    public UserAdminResponse registerUser(UserAdminRequest request) {
        if (request.expectedVersion() != null) throw bad("New accounts must not specify a version");
        User user = new User();
        apply(user, request, true);
        return save(user);
    }

    @Transactional(readOnly = true)
    public List<UserAdminResponse> getAllUsers() {
        return userRepository.findAll(Sort.by(Sort.Direction.DESC,"id")).stream()
                .map(UserAdminResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public Optional<UserAdminResponse> getUserById(Long id) {
        return userRepository.findById(id).map(UserAdminResponse::from);
    }

    @Transactional
    public UserAdminResponse updateUser(Long id, UserAdminRequest request) {
        User user = editable(id, request.expectedVersion());
        apply(user, request, false);
        user.setAuthVersion(user.getAuthVersion() + 1);
        return save(user);
    }

    @Transactional
    public UserAdminResponse setBlocked(Long id, UserStatusRequest request) {
        User user = editable(id, request.expectedVersion());
        if (user.isBlocked() != request.blocked()) {
            user.setBlocked(request.blocked());
            user.setAuthVersion(user.getAuthVersion() + 1);
        }
        return save(user);
    }

    private User editable(Long id, Long expected) {
        userRepository.lockUserId(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"User not found"));
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"User not found"));
        // ADMIN accounts are provisioned separately, not edited or disabled through this UI.
        if ("ADMIN".equalsIgnoreCase(user.getRole())) throw conflict("Administrator accounts are protected");
        if (expected == null || expected != user.getAuthVersion()) throw conflict("Account changed. Refresh and retry");
        return user;
    }

    private void apply(User user, UserAdminRequest request, boolean creating) {
        String role = request.role().trim().toUpperCase(Locale.ROOT);
        if (!role.equals("BUYER") && !role.equals("FARMER")) throw bad("Choose BUYER or FARMER");
        String username = request.username().trim();
        String email = request.email().trim();
        if (username.length() < 3 || username.chars().anyMatch(Character::isISOControl)) throw bad("Invalid username");
        if (userRepository.findByUsername(username).filter(other -> !Objects.equals(other.getId(),user.getId())).isPresent()
                || userRepository.findByEmail(email).filter(other -> !Objects.equals(other.getId(),user.getId())).isPresent()) {
            throw conflict("Username or email is already in use");
        }
        String password = request.password();
        if (creating || (password != null && !password.isEmpty())) {
            if (password == null || password.isBlank() || password.length() < 12
                    || password.getBytes(StandardCharsets.UTF_8).length > 72) {
                throw bad("Use a password of at least 12 characters and at most 72 UTF-8 bytes");
            }
            user.setPassword(passwordEncoder.encode(password));
        }
        user.setUsername(username);
        user.setEmail(email);
        user.setRole(role);
    }

    private UserAdminResponse save(User user) {
        try {
            return UserAdminResponse.from(userRepository.saveAndFlush(user));
        } catch (DataIntegrityViolationException ex) {
            throw conflict("Username or email is already in use");
        }
    }

    private ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST,message);
    }

    private ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT,message);
    }
}
