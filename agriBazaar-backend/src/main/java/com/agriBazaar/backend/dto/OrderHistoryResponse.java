package com.agriBazaar.backend.dto;

import java.util.List;
import org.springframework.data.domain.Page;

public record OrderHistoryResponse(List<OrderResponse> orders, int page, int size,
                                   boolean hasNext, long totalOrders) {
    public static OrderHistoryResponse from(Page<OrderResponse> page) {
        return new OrderHistoryResponse(page.getContent(), page.getNumber(),
                page.getSize(), page.hasNext(), page.getTotalElements());
    }
}
