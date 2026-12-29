package com.agriBazaar.backend.services;

import com.agriBazaar.backend.entities.CartItem;
import com.agriBazaar.backend.repositories.CartItemRepository;
import lombok.AllArgsConstructor;
import com.agriBazaar.backend.repositories.UserRepository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
@AllArgsConstructor
public class CartItemService {
    private final CartItemRepository cartItemRepository;
    private final UserRepository userRepository;

    private void lockUser(Long userId) {
        userRepository.lockUserId(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }

    public CartItem getCartItemForUser(Long id, Long userId) {
        CartItem item = cartItemRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cart item not found"));
        if (item.getCart() == null || item.getCart().getUser() == null ||
                !userId.equals(item.getCart().getUser().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cart item access denied");
        }
        return item;
    }

    public CartItem addCartItemForUser(CartItem request, Long userId) {
        throw new ResponseStatusException(HttpStatus.FORBIDDEN,
            "Use the authenticated /api/cart/add/{userId} endpoint instead");
    }

    @Transactional
    public CartItem updateCartItemForUser(Long id, CartItem request, Long userId) {
        lockUser(userId);
        CartItem item = getCartItemForUser(id, userId);
        if (request.getQuantity() < 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Quantity must be positive");
        }
        item.setQuantity(request.getQuantity());
        return cartItemRepository.save(item);
    }

    @Transactional
    public void deleteCartItemForUser(Long id, Long userId) {
        lockUser(userId);
        CartItem item = getCartItemForUser(id, userId);
        item.getCart().getItems().removeIf(entry -> id.equals(entry.getId()));
        cartItemRepository.delete(item);
    }
}
