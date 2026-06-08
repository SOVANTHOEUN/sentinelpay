package com.sentinelpay.scoring.scoring;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "score_results")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ScoreResult {

    @Id
    @Column(name = "transaction_id")
    private UUID transactionId;

    @Column(name = "risk_score", nullable = false, precision = 4, scale = 3)
    private BigDecimal riskScore;

    @Column(name = "rule_score", nullable = false, precision = 4, scale = 3)
    private BigDecimal ruleScore;

    @Column(name = "ai_score", nullable = false, precision = 4, scale = 3)
    private BigDecimal aiScore;

    @Column(nullable = false, length = 8)
    private String decision;

    @Column(columnDefinition = "TEXT")
    private String reason;

    @Column(name = "scored_at", nullable = false)
    private Instant scoredAt;
}
