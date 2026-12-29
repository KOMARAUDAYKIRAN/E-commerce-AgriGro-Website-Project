package com.agriBazaar.backend.controllers;

import com.agriBazaar.backend.entities.Cart;
import com.agriBazaar.backend.entities.User;
import com.agriBazaar.backend.services.CartService;
import lombok.AllArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@AllArgsConstructor
@RequestMapping("/api/cart")
public class CartController {
    private final CartService cartService;

    private void verifyOwner(Long userId, Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof User user)
                || !user.getId().equals(userId)) {
            throw new AccessDeniedException("Cart access denied");
        }
    }

    @GetMapping("/{userId}")
    public ResponseEntity<Cart> getCart(@PathVariable Long userId, Authentication authentication) {
        verifyOwner(userId, authentication);
        return ResponseEntity.ok(cartService.getCartByUserId(userId));
    }

    @PostMapping("/add/{userId}")
    public ResponseEntity<Cart> addToCart(@PathVariable Long userId, @RequestParam Long productId,
                                           @RequestParam int quantity, Authentication authentication) {
        verifyOwner(userId, authentication);
        return ResponseEntity.ok(cartService.addItemToCart(userId, productId, quantity));
    }

    @DeleteMapping("/remove/{itemId}")
    public ResponseEntity<Void> removeItem(@PathVariable Long itemId, Authentication authentication) {
        User user = requireUser(authentication);
        cartService.removeItemForUser(itemId, user.getId());
        return ResponseEntity.noContent().build();
    }

    private User requireUser(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof User user)) {
            throw new AccessDeniedException("Authentication required");
        }
        return user;
    }
}
