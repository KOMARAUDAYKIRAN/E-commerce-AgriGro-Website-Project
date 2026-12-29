package com.agriBazaar.backend.controllers;

import com.agriBazaar.backend.entities.Order;
import com.agriBazaar.backend.services.OrderService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import com.agriBazaar.backend.entities.User;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    @Autowired
    private OrderService orderService;

    @PostMapping("/place")
    public Order placeOrder(@RequestParam Long userId, @RequestBody List<Long> productIds, Authentication authentication) {
        User actor = requireUser(authentication);
        if (!actor.getId().equals(userId)) throw new AccessDeniedException("Cannot place orders for another user");
        return orderService.placeOrder(userId, productIds);
    }

    @GetMapping
    public List<Order> getAllOrders(Authentication authentication) {
        requireAdmin(authentication);
        return orderService.getAllOrders();
    }

    @GetMapping("/{id}")
    public ResponseEntity<Order> getOrderById(@PathVariable Long id, Authentication authentication) {
        User actor = requireUser(authentication);
        return orderService.getOrderById(id)
                .map(order -> {
                    if (!"ADMIN".equalsIgnoreCase(actor.getRole()) &&
                            (order.getUser() == null || !actor.getId().equals(order.getUser().getId()))) {
                        throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found");
                    }
                    return ResponseEntity.ok(order);
                })
                .orElse(ResponseEntity.notFound().build());
    }
    private User requireUser(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof User user))
            throw new AccessDeniedException("Authentication required");
        return user;
    }
    private void requireAdmin(Authentication authentication) {
        if (!"ADMIN".equalsIgnoreCase(requireUser(authentication).getRole()))
            throw new AccessDeniedException("Admin access required");
    }
}

