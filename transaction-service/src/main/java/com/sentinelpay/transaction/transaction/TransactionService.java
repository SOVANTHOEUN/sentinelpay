package com.sentinelpay.transaction.transaction;

import com.sentinelpay.common.event.TransactionEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class TransactionService {

    private final TransactionRepository repository;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Value("${sentinelpay.kafka.topics.transactions-incoming:transactions.incoming}")
    private String incomingTopic;

    @Transactional
    public Transaction create(TransactionRequest req) {
        Transaction txn = Transaction.builder()
                .id(UUID.randomUUID())
                .accountId(req.accountId())
                .amount(req.amount())
                .currency(req.currency())
                .merchantId(req.merchantId())
                .merchantCategory(req.merchantCategory())
                .channel(req.channel())
                .latitude(req.latitude())
                .longitude(req.longitude())
                .deviceId(req.deviceId())
                .createdAt(Instant.now())
                .build();

        repository.save(txn);

        TransactionEvent event = new TransactionEvent(
                txn.getId(), txn.getAccountId(), txn.getAmount(),
                txn.getCurrency(), txn.getMerchantId(), txn.getMerchantCategory(),
                txn.getChannel(), txn.getLatitude(), txn.getLongitude(),
                txn.getDeviceId(), txn.getCreatedAt()
        );

        kafkaTemplate.send(incomingTopic, txn.getId().toString(), event);
        log.info("Transaction {} published to {}", txn.getId(), incomingTopic);

        return txn;
    }
}
