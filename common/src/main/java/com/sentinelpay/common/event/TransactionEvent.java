package com.sentinelpay.common.event;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TransactionEvent(
        UUID id,
        UUID accountId,
        BigDecimal amount,
        String currency,
        String merchantId,
        String merchantCategory,
        String channel,
        Double latitude,
        Double longitude,
        String deviceId,
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        Instant createdAt
) {}
