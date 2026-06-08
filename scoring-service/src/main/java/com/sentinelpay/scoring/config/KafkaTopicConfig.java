package com.sentinelpay.scoring.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaTopicConfig {

    @Value("${sentinelpay.kafka.topics.transactions-scored:transactions.scored}")
    private String scoredTopic;

    @Bean
    public NewTopic transactionsScored() {
        return TopicBuilder.name(scoredTopic)
                .partitions(3)
                .replicas(1)
                .build();
    }
}
