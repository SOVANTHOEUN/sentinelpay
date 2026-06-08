package com.sentinelpay.scoring.consumer;

import com.sentinelpay.common.event.TransactionEvent;
import com.sentinelpay.scoring.scoring.ScoringService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class TransactionConsumer {

    private final ScoringService scoringService;

    @KafkaListener(
            topics = "${sentinelpay.kafka.topics.transactions-incoming:transactions.incoming}",
            groupId = "${spring.kafka.consumer.group-id:scoring-group}"
    )
    public void consume(TransactionEvent event) {
        log.info("Received txn={} account={} amount={} {}",
                event.id(), event.accountId(), event.amount(), event.currency());
        scoringService.score(event);
    }
}
