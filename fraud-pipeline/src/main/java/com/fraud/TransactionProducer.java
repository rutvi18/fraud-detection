package com.fraud;

import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;

import java.util.Properties;
import java.util.Random;

public class TransactionProducer {
    public static void main(String[] args) throws InterruptedException {
        Properties props = new Properties();
        props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, "localhost:9092");
        props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
        props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());

        KafkaProducer<String, String> producer = new KafkaProducer<>(props);
        Random random = new Random();

        while (true) {
            String userId = "user_" + (random.nextInt(100) + 1);
            double amount = 5.0 + (1500.0 - 5.0) * random.nextDouble();
            long timestamp = System.currentTimeMillis();

            // Construct JSON payload
            String jsonPayload = String.format("{\"userId\":\"%s\", \"amount\":%.2f, \"timestamp\":%d}",
                                                userId, amount, timestamp);

            // Send to Kafka
            ProducerRecord<String, String> record = new ProducerRecord<>("raw-transactions", userId, jsonPayload);
            producer.send(record, (metadata, exception) -> {
                if (exception == null) {
                    System.out.println("Sent: " + jsonPayload);
                } else {
                    exception.printStackTrace();
                }
            });

            Thread.sleep(500); // Simulate 2 transactions per second
        }
    }
}
