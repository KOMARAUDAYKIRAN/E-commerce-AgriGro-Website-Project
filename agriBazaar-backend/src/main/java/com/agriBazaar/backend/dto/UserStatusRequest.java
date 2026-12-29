package com.agriBazaar.backend.dto;

import jakarta.validation.constraints.NotNull;

public record UserStatusRequest(@NotNull Boolean blocked, @NotNull Long expectedVersion) {}
