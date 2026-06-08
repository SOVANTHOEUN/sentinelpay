package com.sentinelpay.transaction.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaTopicConfig {

    @Value("${sentinelpay.kafka.topics.transactions-incoming:transactions.incoming}")
    private String incomingTopic;

    @Bean
    public NewTopic transactionsIncoming() {
        return TopicBuilder.name(incomingTopic)
                .partitions(3)
                .replicas(1)
                .build();
    }
}
