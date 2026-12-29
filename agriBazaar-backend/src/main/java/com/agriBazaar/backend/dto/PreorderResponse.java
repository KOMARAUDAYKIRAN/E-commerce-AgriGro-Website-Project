package com.agriBazaar.backend.dto;

import com.agriBazaar.backend.entities.PreOrder;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record PreorderResponse(Long id, Item product, Buyer buyer, LocalDateTime createdAt) {
    public record Item(Long id,String name,String description,String imageUrl,Double expectedPrice,LocalDate expectedHarvestDate) {}
    public record Buyer(Long id) {}
    public static PreorderResponse from(PreOrder order) {
        var p=order.getProduct();
        return new PreorderResponse(order.getId(),p==null?null:new Item(p.getId(),p.getName(),p.getDescription(),p.getImageUrl(),p.getExpectedPrice(),p.getExpectedHarvestDate()),
                order.getBuyer()==null?null:new Buyer(order.getBuyer().getId()),order.getCreatedAt());
    }
}
