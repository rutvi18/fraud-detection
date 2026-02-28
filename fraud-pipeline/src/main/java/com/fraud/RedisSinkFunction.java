package com.fraud;

import org.apache.flink.api.connector.sink2.Sink;
import org.apache.flink.api.connector.sink2.SinkWriter;
import org.apache.flink.api.connector.sink2.WriterInitContext;
import redis.clients.jedis.Jedis;

import java.io.IOException;

public class RedisSinkFunction implements Sink<TransactionInfo> {

    @Override
    public SinkWriter<TransactionInfo> createWriter(WriterInitContext context) throws IOException {
        return new RedisWriter();
    }

    private static class RedisWriter implements SinkWriter<TransactionInfo> {
        private final Jedis jedis;

        RedisWriter() {
            this.jedis = new Jedis("localhost", 6379);
        }

        @Override
        public void write(TransactionInfo value, Context context) throws IOException {
            String key = "user:" + value.getUserId() + ":features";
            jedis.hset(key, "total_spent_1min", String.valueOf(value.getAmount()));
            jedis.hset(key, "tx_count_1min", String.valueOf(value.getCount()));
        }

        @Override
        public void flush(boolean endOfInput) throws IOException {}

        @Override
        public void close() {
            if (jedis != null) jedis.close();
        }
    }
}
