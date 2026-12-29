package com.agriBazaar.backend.dto;

/** Legacy nested product/buyer IDs are accepted only after checking the authenticated actor. */
public record PreorderRequest(Long productId, Ref product, Ref buyer) {
    public record Ref(Long id) {}
}
