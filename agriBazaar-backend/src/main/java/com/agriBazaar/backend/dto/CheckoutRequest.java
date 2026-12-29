package com.agriBazaar.backend.dto;

import java.math.BigDecimal;
import java.util.Map;

/** A review snapshot, not authoritative order data. The server checks it against the locked cart. */
public record CheckoutRequest(Map<Long, Integer> quantities, BigDecimal expectedTotal) {}
