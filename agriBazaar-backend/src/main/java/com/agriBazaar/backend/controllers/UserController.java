package com.agriBazaar.backend.controllers;

import com.agriBazaar.backend.entities.User;
import com.agriBazaar.backend.services.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/users")
public class UserController {

    @Autowired
    private UserService userService;

    @PostMapping
    public User registerUser(@RequestBody User user, Authentication authentication) {
        requireAdmin(authentication);
        return userService.registerUser(user);
    }

    @GetMapping
    public List<User> getAllUsers(Authentication authentication) {
        requireAdmin(authentication);
        return userService.getAllUsers();
    }

    @GetMapping("/{id}")
    public ResponseEntity<User> getUserById(@PathVariable Long id, Authentication authentication) {
        requireAdmin(authentication);
        return userService.getUserById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/{id}")
    public User updateUser(@PathVariable Long id, @RequestBody User updatedUser, Authentication authentication) {
        requireAdmin(authentication);
        return userService.updateUser(id, updatedUser);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteUser(@PathVariable Long id, Authentication authentication) {
        requireAdmin(authentication);
        userService.deleteUser(id);
        return ResponseEntity.noContent().build();
    }
    private void requireAdmin(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof User actor)
                || !"ADMIN".equalsIgnoreCase(actor.getRole()))
            throw new AccessDeniedException("Admin access required");
    }
}
