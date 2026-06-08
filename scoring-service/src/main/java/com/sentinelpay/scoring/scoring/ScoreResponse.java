package com.sentinelpay.scoring.scoring;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ScoreResponse(
        UUID transactionId,
        BigDecimal riskScore,
        BigDecimal ruleScore,
        BigDecimal aiScore,
        String decision,
        String reason,
        Instant scoredAt
) {
    static ScoreResponse from(ScoreResult r) {
        return new ScoreResponse(
                r.getTransactionId(), r.getRiskScore(), r.getRuleScore(),
                r.getAiScore(), r.getDecision(), r.getReason(), r.getScoredAt()
        );
    }
}
