package com.agriBazaar.backend.services;

import com.agriBazaar.backend.entities.Cart;
import com.agriBazaar.backend.entities.CartItem;
import com.agriBazaar.backend.entities.Product;
import com.agriBazaar.backend.entities.User;
import com.agriBazaar.backend.repositories.CartItemRepository;
import com.agriBazaar.backend.repositories.CartRepository;
import com.agriBazaar.backend.repositories.ProductRepository;
import com.agriBazaar.backend.repositories.UserRepository;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Service
@AllArgsConstructor
public class CartService {

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;

    private void lockUser(Long userId) {
        userRepository.lockUserId(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }

    @Transactional
    public Cart addItemToCart(Long userId, Long productId, int quantity) {
        if (quantity < 1) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Quantity must be positive");
        lockUser(userId);
        Cart cart = getOrCreateCart(userId);
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
        if (product.getExpectedHarvestDate()!=null) throw new ResponseStatusException(HttpStatus.CONFLICT,"Use preorder for harvest listings");
        CartItem cartItem = new CartItem();
        cartItem.setCart(cart);
        cartItem.setProduct(product);
        cartItem.setQuantity(quantity);
        cartItem.setPrice(product.getPrice());
        cart.getItems().add(cartItem);
        cartItemRepository.save(cartItem);
        return cartRepository.save(cart);
    }

    @Transactional
    public Cart getCartByUserId(Long userId) {
        lockUser(userId);
        return getOrCreateCart(userId);
    }

    private Cart getOrCreateCart(Long userId) {
        return cartRepository.findByUserId(userId).orElseGet(() -> {
            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
            Cart newCart = new Cart();
            newCart.setUser(user);
            return cartRepository.save(newCart);
        });
    }

    @Transactional
    public void removeItemForUser(Long cartItemId, Long userId) {
        lockUser(userId);
        CartItem item = cartItemRepository.findById(cartItemId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cart item not found"));
        if (item.getCart() == null || item.getCart().getUser() == null
                || !userId.equals(item.getCart().getUser().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cart item access denied");
        }
        item.getCart().getItems().removeIf(entry -> cartItemId.equals(entry.getId()));
        cartItemRepository.delete(item);
    }
}
