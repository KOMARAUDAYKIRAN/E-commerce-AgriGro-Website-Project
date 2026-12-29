package com.agriBazaar.backend.controllers;

import com.agriBazaar.backend.config.ActorAccess;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/account")
public class AccountController {
    public record Account(Long id, String username, String role) {}
    @GetMapping("/me")
    public Account me(Authentication authentication) {
        var actor = ActorAccess.user(authentication);
        return new Account(actor.getId(),actor.getUsername(),actor.getRole() == null ? "BUYER" : actor.getRole());
    }
}
