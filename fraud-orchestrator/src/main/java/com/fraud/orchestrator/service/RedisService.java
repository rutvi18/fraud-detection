package com.fraud.orchestrator.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.JedisPool;

import java.util.Collections;
import java.util.Map;

@Service
public class RedisService {

    private static final Logger log = LoggerFactory.getLogger(RedisService.class);

    private final JedisPool jedisPool;

    public RedisService(JedisPool jedisPool) {
        this.jedisPool = jedisPool;
    }

    /**
     * Fetches velocity features written by the Flink job.
     * Key pattern: user:{userId}:features
     * Fields: total_spent_1min, tx_count_1min
     *
     * Returns an empty map if the user has no prior window data in Redis.
     */
    public Map<String, String> getUserFeatures(String userId) {
        try (Jedis jedis = jedisPool.getResource()) {
            Map<String, String> features = jedis.hgetAll("user:" + userId + ":features");
            return features == null ? Collections.emptyMap() : features;
        } catch (Exception e) {
            log.warn("Redis lookup failed for userId={}, defaulting to empty features: {}", userId, e.getMessage());
            return Collections.emptyMap();
        }
    }
}
