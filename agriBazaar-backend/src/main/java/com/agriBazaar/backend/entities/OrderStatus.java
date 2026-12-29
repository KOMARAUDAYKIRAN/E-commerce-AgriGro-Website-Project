package com.agriBazaar.backend.entities;

import java.util.Locale;

public enum OrderStatus {
    UNKNOWN, PENDING, PROCESSING, SHIPPED, DELIVERED;

    public String apiValue() {
        return name().toLowerCase(Locale.ROOT);
    }

    public OrderStatus next() {
        return switch (this) {
            case PENDING -> PROCESSING;
            case PROCESSING -> SHIPPED;
            case SHIPPED -> DELIVERED;
            default -> null;
        };
    }
}
