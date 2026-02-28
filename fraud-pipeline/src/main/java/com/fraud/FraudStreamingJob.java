package com.fraud;

import org.apache.flink.api.common.eventtime.WatermarkStrategy;
import org.apache.flink.api.common.serialization.SimpleStringSchema;
import org.apache.flink.connector.kafka.source.KafkaSource;
import org.apache.flink.connector.kafka.source.enumerator.initializer.OffsetsInitializer;
import org.apache.flink.streaming.api.datastream.DataStream;
import org.apache.flink.streaming.api.environment.StreamExecutionEnvironment;
import org.apache.flink.streaming.api.windowing.assigners.TumblingProcessingTimeWindows;
import java.time.Duration;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

public class FraudStreamingJob {
    public static void main(String[] args) throws Exception {
        // 1. Set up the execution environment
        final StreamExecutionEnvironment env = StreamExecutionEnvironment.getExecutionEnvironment();

        // 2. Configure Kafka Source
        KafkaSource<String> source = KafkaSource.<String>builder()
                .setBootstrapServers("localhost:9092")
                .setTopics("raw-transactions")
                .setGroupId("fraud-group")
                .setStartingOffsets(OffsetsInitializer.latest())
                .setValueOnlyDeserializer(new SimpleStringSchema())
                .build();

        DataStream<String> rawStream = env.fromSource(source, WatermarkStrategy.noWatermarks(), "Kafka Source");

        // 3. Process the Stream
        rawStream
            // Parse JSON to custom POJO
            .map(json -> {
                ObjectMapper mapper = new ObjectMapper();
                JsonNode node = mapper.readTree(json);
                return new TransactionInfo(
                    node.get("userId").asText(),
                    node.get("amount").asDouble()
                );
            })
            // Group by User ID
            .keyBy(TransactionInfo::getUserId)
            // Apply a 1-minute Tumbling Window
            .window(TumblingProcessingTimeWindows.of(Duration.ofMinutes(1)))
            // Calculate sum of amounts and count (using a custom reduce/aggregate function)
            .reduce((t1, t2) -> new TransactionInfo(
                t1.getUserId(),
                t1.getAmount() + t2.getAmount(),
                t1.getCount() + t2.getCount()
            ))
            // 4. Send to Redis (See Step 4)
            .sinkTo(new RedisSinkFunction());

        env.execute("Fraud Detection Aggregation Job");
    }
}
