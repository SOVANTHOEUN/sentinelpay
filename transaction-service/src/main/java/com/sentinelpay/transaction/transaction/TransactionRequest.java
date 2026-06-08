package com.sentinelpay.transaction.transaction;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record TransactionRequest(
        @NotNull UUID accountId,
        @NotNull @Positive BigDecimal amount,
        @NotBlank @Size(min = 3, max = 3) String currency,
        @NotBlank @Size(max = 64) String merchantId,
        @NotBlank @Size(max = 32) String merchantCategory,
        @NotBlank @Size(max = 16) String channel,
        Double latitude,
        Double longitude,
        @Size(max = 64) String deviceId
) {}
