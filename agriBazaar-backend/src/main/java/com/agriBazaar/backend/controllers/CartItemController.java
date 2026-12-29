package com.agriBazaar.backend.controllers;

import com.agriBazaar.backend.entities.CartItem;
import com.agriBazaar.backend.entities.User;
import com.agriBazaar.backend.services.CartItemService;
import lombok.AllArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@AllArgsConstructor
@RequestMapping("/api/cart-items")
public class CartItemController {
    private final CartItemService cartItemService;

    private Long currentUserId(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof User user)) {
            throw new AccessDeniedException("Authentication required");
        }
        return user.getId();
    }

    @GetMapping("/getAllItems")
    public void getAllCartItems() {
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Global cart item listing is disabled");
    }

    @GetMapping("/get/{id}")
    public CartItem getCartItemById(@PathVariable Long id, Authentication authentication) {
        return cartItemService.getCartItemForUser(id, currentUserId(authentication));
    }

    @PostMapping("/add")
    public CartItem addCartItem(@RequestBody CartItem cartItem, Authentication authentication) {
        return cartItemService.addCartItemForUser(cartItem, currentUserId(authentication));
    }

    @PutMapping("/update/{id}")
    public CartItem updateCartItem(@PathVariable Long id, @RequestBody CartItem cartItem,
                                    Authentication authentication) {
        return cartItemService.updateCartItemForUser(id, cartItem, currentUserId(authentication));
    }

    @DeleteMapping("/delete/{id}")
    public void deleteCartItem(@PathVariable Long id, Authentication authentication) {
        cartItemService.deleteCartItemForUser(id, currentUserId(authentication));
    }
}
