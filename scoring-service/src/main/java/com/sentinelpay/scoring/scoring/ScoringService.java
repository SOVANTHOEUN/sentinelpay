package com.sentinelpay.scoring.scoring;

import com.sentinelpay.common.event.ScoredEvent;
import com.sentinelpay.common.event.TransactionEvent;
import com.sentinelpay.scoring.velocity.VelocityEngine;
import com.sentinelpay.scoring.velocity.VelocityResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ScoringService {

    private final VelocityEngine velocityEngine;
    private final ScoreResultRepository repository;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Value("${sentinelpay.kafka.topics.transactions-scored:transactions.scored}")
    private String scoredTopic;

    // Weekend 3-4: change to 0.6 / 0.4 when AI layer is added
    @Value("${sentinelpay.scoring.rule-weight:1.0}")
    private double ruleWeight;

    @Value("${sentinelpay.scoring.ai-weight:0.0}")
    private double aiWeight;

    public void score(TransactionEvent txn) {
        VelocityResult velocity = velocityEngine.evaluate(txn);

        double ruleScore = velocity.score();
        double aiScore = 0.0;
        double riskScore = Math.min(1.0, ruleScore * ruleWeight + aiScore * aiWeight);

        Decision decision = Decision.fromScore(riskScore);
        String reason = buildReason(velocity);

        ScoreResult result = ScoreResult.builder()
                .transactionId(txn.id())
                .riskScore(scale(riskScore))
                .ruleScore(scale(ruleScore))
                .aiScore(scale(aiScore))
                .decision(decision.name())
                .reason(reason)
                .scoredAt(Instant.now())
                .build();

        repository.save(result);

        ScoredEvent event = new ScoredEvent(txn.id(), result.getRiskScore(),
                decision.name(), reason, result.getScoredAt());
        kafkaTemplate.send(scoredTopic, txn.id().toString(), event);

        log.info("Scored txn={} risk={} decision={} rules={}",
                txn.id(), result.getRiskScore(), decision, velocity.firedRules().size());
    }

    private String buildReason(VelocityResult result) {
        if (result.firedRules().isEmpty()) return "No suspicious patterns detected";
        return result.firedRules().stream()
                .map(r -> r.description())
                .collect(Collectors.joining("; "));
    }

    private BigDecimal scale(double value) {
        return BigDecimal.valueOf(value).setScale(3, RoundingMode.HALF_UP);
    }
}
