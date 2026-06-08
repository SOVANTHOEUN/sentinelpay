package com.sentinelpay.common.event;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ScoredEvent(
        UUID transactionId,
        BigDecimal riskScore,
        String decision,
        String reason,
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        Instant scoredAt
) {}
