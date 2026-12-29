package com.agriBazaar.backend.dto;

import com.agriBazaar.backend.entities.User;

/** Do not expose credentials, authentication metadata, carts or related entity graphs. */
public record UserAdminResponse(Long id, String username, String email, String role,
                                String status, long version) {
    public static UserAdminResponse from(User user) {
        return new UserAdminResponse(user.getId(), user.getUsername(), user.getEmail(),
                user.getRole() == null || user.getRole().isBlank() ? "BUYER" : user.getRole(),
                user.isBlocked() ? "blocked" : "active", user.getAuthVersion());
    }
}
