package com.fraud.orchestrator.service;

import com.fraud.orchestrator.model.TransactionRequest;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class KafkaPublisherService {

    private static final Logger log = LoggerFactory.getLogger(KafkaPublisherService.class);

    private final KafkaProducer<String, String> producer;
    private final String topic;

    public KafkaPublisherService(KafkaProducer<String, String> producer,
                                  @Value("${kafka.topic.raw-transactions}") String topic) {
        this.producer = producer;
        this.topic = topic;
    }

    /**
     * Publishes the transaction to Kafka asynchronously (fire-and-forget).
     * Flink will pick it up and update the Redis velocity counters.
     * This call does NOT block the HTTP response path.
     */
    public void publishAsync(TransactionRequest tx) {
        long ts = tx.getTimestamp() > 0 ? tx.getTimestamp() : System.currentTimeMillis();
        String json = String.format(
                "{\"userId\":\"%s\",\"amount\":%.2f,\"timestamp\":%d}",
                tx.getUserId(), tx.getAmount(), ts);

        ProducerRecord<String, String> record = new ProducerRecord<>(topic, tx.getUserId(), json);
        producer.send(record, (meta, ex) -> {
            if (ex != null) {
                log.warn("Failed to publish transaction to Kafka for userId={}: {}",
                        tx.getUserId(), ex.getMessage());
            }
        });
    }
}
