package com.agriBazaar.backend.dto;

/** Compare-and-set prevents a stale admin screen from advancing a changed order. */
public record OrderStatusRequest(String expectedStatus, String status) {}
