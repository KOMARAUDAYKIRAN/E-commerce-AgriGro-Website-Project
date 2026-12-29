package com.agriBazaar.backend.config;

import com.agriBazaar.backend.entities.User;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;

public final class ActorAccess {
    private ActorAccess() {}
    public static User user(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof User user) || user.isBlocked()) {
            throw new AccessDeniedException("Authentication required");
        }
        return user;
    }
    public static User farmer(Authentication authentication) {
        User user = user(authentication);
        requireFarmer(user);
        return user;
    }
    public static void requireFarmer(User actor) {
        if (actor == null || actor.isBlocked() || !"FARMER".equalsIgnoreCase(actor.getRole())) {
            throw new AccessDeniedException("Farmer account required");
        }
    }
    public static void sameUser(User actor, Long suppliedId) {
        if (suppliedId != null && !actor.getId().equals(suppliedId)) {
            throw new AccessDeniedException("Cannot act for another account");
        }
    }
}
