package com.agriBazaar.backend.dto;

import com.agriBazaar.backend.entities.Order;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Explicit allowlist: no password, cart, farmer account or nested user entity. */
public record OrderResponse(Long id, LocalDateTime orderDate, BigDecimal totalAmount,
                            String status, LocalDateTime statusUpdatedAt, String paymentStatus, Customer user,
                            List<ProductSummary> products, List<Line> items) {
    public record Customer(Long id, String username) {}
    public record ProductSummary(Long id, String name) {}
    public record Line(Long productId, String productName, int quantity,
                       BigDecimal unitPrice, BigDecimal lineTotal) {}

    public static OrderResponse from(Order order) {
        var lines = order.getLines().stream().map(line -> new Line(
                line.getProductId(), line.getProductName(), line.getQuantity(),
                line.getUnitPrice(), line.lineTotal())).toList();
        var products = lines.isEmpty()
                ? order.getProducts().stream().map(p -> new ProductSummary(p.getId(), p.getName())).toList()
                : lines.stream().map(line -> new ProductSummary(line.productId(), line.productName())).toList();
        var user = order.getUser();
        return new OrderResponse(order.getId(), order.getOrderDate(),
                lines.isEmpty() ? BigDecimal.valueOf(order.getTotalAmount())
                        : lines.stream().map(Line::lineTotal).reduce(BigDecimal.ZERO, BigDecimal::add),
                order.getFulfillmentStatus().apiValue(), order.getStatusUpdatedAt(),
                lines.isEmpty() ? "unknown" : "unpaid",
                user == null ? null : new Customer(user.getId(), user.getUsername()), products, lines);
    }
}
