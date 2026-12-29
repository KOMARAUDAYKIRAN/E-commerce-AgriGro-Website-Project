package com.agriBazaar.backend.dto;

import java.math.BigDecimal;

public record BidRequest(BigDecimal bidAmount,Long userId) {}
