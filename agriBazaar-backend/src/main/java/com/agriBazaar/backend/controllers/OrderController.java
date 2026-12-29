package com.agriBazaar.backend.controllers;

import com.agriBazaar.backend.dto.OrderResponse;
import com.agriBazaar.backend.dto.CheckoutRequest;
import com.agriBazaar.backend.dto.OrderHistoryResponse;
import com.agriBazaar.backend.dto.OrderStatusRequest;
import java.util.Map;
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
    public OrderResponse placeOrder(@RequestParam Long userId, @RequestBody List<Long> productIds, Authentication authentication) {
        User actor = requireUser(authentication);
        if (!actor.getId().equals(userId)) throw new AccessDeniedException("Cannot place orders for another user");
        return orderService.placeOrder(userId, productIds);
    }

    @PostMapping("/checkout")
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse checkout(@RequestBody CheckoutRequest request, Authentication authentication) {
        return orderService.checkout(requireUser(authentication).getId(), request);
    }

    @GetMapping
    public List<OrderResponse> getAllOrders(Authentication authentication) {
        requireAdmin(authentication);
        return orderService.getAllOrders();
    }

    @GetMapping("/me")
    public OrderHistoryResponse getMyOrders(@RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "20") int size,
                                           Authentication authentication) {
        return orderService.getMyOrders(requireUser(authentication), page, size);
    }

    @GetMapping("/admin/session")
    public Map<String, String> adminSession(Authentication authentication) {
        requireAdmin(authentication);
        return Map.of("username", requireUser(authentication).getUsername());
    }

    @PutMapping("/{id}/status")
    public OrderResponse updateStatus(@PathVariable Long id, @RequestBody OrderStatusRequest request,
                                      Authentication authentication) {
        requireAdmin(authentication);
        return orderService.updateStatus(id, request, requireUser(authentication));
    }

    @GetMapping("/{id}")
    public ResponseEntity<OrderResponse> getOrderById(@PathVariable Long id, Authentication authentication) {
        return orderService.getOrderById(id, requireUser(authentication))
                .map(ResponseEntity::ok)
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

