package org.lahlou.net.analyticsservice.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.annotation.EnableKafkaStreams;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
@EnableKafka
@EnableKafkaStreams
public class KafkaTopicsConfig {

    public static final String OPERATIONS_TOPIC = "bank-operations";

    /** Créé s'il n'existe pas encore (Kafka Streams refuse de démarrer sans topic source). */
    @Bean
    NewTopic bankOperationsTopic() {
        return TopicBuilder.name(OPERATIONS_TOPIC).partitions(1).replicas(1).build();
    }
}
