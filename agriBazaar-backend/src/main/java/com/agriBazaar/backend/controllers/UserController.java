package com.agriBazaar.backend.controllers;

import com.agriBazaar.backend.dto.*;
import com.agriBazaar.backend.entities.User;
import com.agriBazaar.backend.services.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/users")
public class UserController {
    private final UserService userService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserAdminResponse registerUser(@Valid @RequestBody UserAdminRequest user, Authentication authentication) {
        requireAdmin(authentication);
        return userService.registerUser(user);
    }

    @GetMapping
    public List<UserAdminResponse> getAllUsers(Authentication authentication) {
        requireAdmin(authentication);
        return userService.getAllUsers();
    }

    @GetMapping("/{id}")
    public ResponseEntity<UserAdminResponse> getUserById(@PathVariable Long id, Authentication authentication) {
        requireAdmin(authentication);
        return userService.getUserById(id).map(ResponseEntity::ok).orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/{id}")
    public UserAdminResponse updateUser(@PathVariable Long id, @Valid @RequestBody UserAdminRequest user, Authentication authentication) {
        requireAdmin(authentication);
        return userService.updateUser(id, user);
    }

    @PutMapping("/{id}/status")
    public UserAdminResponse updateStatus(@PathVariable Long id, @Valid @RequestBody UserStatusRequest request, Authentication authentication) {
        requireAdmin(authentication);
        return userService.setBlocked(id, request);
    }

    @DeleteMapping("/{id}")
    public void deleteUser(@PathVariable Long id, Authentication authentication) {
        requireAdmin(authentication);
        // Prevent cascading deletion of bids, auctions, cart data and historical account links.
        throw new ResponseStatusException(HttpStatus.CONFLICT,"Use account blocking instead of permanent deletion");
    }

    private void requireAdmin(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof User actor)
                || actor.isBlocked() || !"ADMIN".equalsIgnoreCase(actor.getRole())) {
            throw new AccessDeniedException("Admin access required");
        }
    }
}
