package org.lahlou.net.ebankservice.kafka;

import org.apache.kafka.clients.admin.NewTopic;
import org.lahlou.net.ebankservice.entities.Operation;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.Locale;

/** Publie un événement JSON dans le topic Kafka "bank-operations" après l'enregistrement d'une opération. */
@Component
public class OperationEventPublisher {

    public static final String TOPIC = "bank-operations";

    private final KafkaTemplate<String, String> kafkaTemplate;

    public OperationEventPublisher(KafkaTemplate<String, String> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    @Bean
    NewTopic bankOperationsTopic() {
        return TopicBuilder.name(TOPIC).partitions(1).replicas(1).build();
    }

    public void publish(Operation op) {
        String json = String.format(Locale.ROOT,
                "{\"operationId\":\"%d\",\"accountId\":\"%s\",\"customerId\":\"%d\",\"type\":\"%s\",\"amount\":%s,\"timestamp\":\"%s\"}",
                op.getId(), op.getAccountId(), op.getCustomerId(), op.getType(),
                Double.toString(op.getAmount()), op.getCreatedAt());
        kafkaTemplate.send(TOPIC, op.getAccountId(), json);
    }
}
