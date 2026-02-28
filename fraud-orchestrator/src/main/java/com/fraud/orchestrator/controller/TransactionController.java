package com.fraud.orchestrator.controller;

import com.fraud.orchestrator.model.DecisionResponse;
import com.fraud.orchestrator.model.MlPredictRequest;
import com.fraud.orchestrator.model.MlPredictResponse;
import com.fraud.orchestrator.model.TransactionRecord;
import com.fraud.orchestrator.model.TransactionRequest;
import com.fraud.orchestrator.service.KafkaPublisherService;
import com.fraud.orchestrator.service.MlApiService;
import com.fraud.orchestrator.service.RedisService;
import com.fraud.orchestrator.service.TransactionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.web.bind.annotation.*;

import java.sql.Timestamp;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class TransactionController {

    private static final Logger log = LoggerFactory.getLogger(TransactionController.class);

    private final RedisService redisService;
    private final MlApiService mlApiService;
    private final KafkaPublisherService kafkaPublisher;
    private final TransactionService transactionService;
    private final SimpMessagingTemplate messagingTemplate;

    @Value("${rules.decline.threshold}")
    private double declineThreshold;

    @Value("${rules.challenge.threshold}")
    private double challengeThreshold;

    public TransactionController(RedisService redisService,
                                  MlApiService mlApiService,
                                  KafkaPublisherService kafkaPublisher,
                                  TransactionService transactionService,
                                  SimpMessagingTemplate messagingTemplate) {
        this.redisService = redisService;
        this.mlApiService = mlApiService;
        this.kafkaPublisher = kafkaPublisher;
        this.transactionService = transactionService;
        this.messagingTemplate = messagingTemplate;
    }

    /**
     * POST /api/v1/process-transaction
     *
     * Critical path (target < 50 ms):
     *   1. Parse request
     *   2. Fetch velocity features from Redis  (~1-2 ms LAN)
     *   3. Build ML payload and call FastAPI    (~10-20 ms local)
     *   4. Apply rule engine → decision
     *   5. Publish to Kafka async (fire-and-forget, does NOT block response)
     */
    @PostMapping("/process-transaction")
    public ResponseEntity<DecisionResponse> processTransaction(
            @RequestBody TransactionRequest request) {

        long start = System.currentTimeMillis();
        String txId = UUID.randomUUID().toString();

        // ── Step 1: Fetch velocity features from Redis ──────────────────────
        Map<String, String> redisFeatures = redisService.getUserFeatures(request.getUserId());

        double totalSpent1min = parseDouble(redisFeatures.get("total_spent_1min"), 0.0);
        double txCount1min    = parseDouble(redisFeatures.get("tx_count_1min"),    0.0);

        log.debug("txId={} userId={} redisFeatures: totalSpent={} txCount={}",
                txId, request.getUserId(), totalSpent1min, txCount1min);

        // ── Step 2: Build ML request and call FastAPI ────────────────────────
        long ts = request.getTimestamp() > 0 ? request.getTimestamp() : System.currentTimeMillis();
        MlPredictRequest mlRequest = request.hasRealFeatures()
                ? MlPredictRequest.fromRealFeatures(request.getVFeatures(), request.getAmount(), ts)
                : MlPredictRequest.from(totalSpent1min, txCount1min, request.getAmount(), ts);

        MlPredictResponse mlResponse = mlApiService.predict(mlRequest);
        double riskScore = mlResponse.getRiskScore();

        // ── Step 3: Rule Engine ──────────────────────────────────────────────
        DecisionResponse decision = applyRules(txId, request.getUserId(), riskScore);

        // ── Step 4: Persist to PostgreSQL for audit trail ────────────────────
        TransactionRecord record = new TransactionRecord();
        record.setTransactionId(txId);
        record.setUserId(request.getUserId());
        record.setAmount(request.getAmount());
        record.setMerchantId(request.getMerchantId());
        record.setMlRiskScore(riskScore);
        record.setStatus(decision.getStatus());
        record.setCreatedAt(new Timestamp(System.currentTimeMillis()));
        transactionService.save(record);

        // ── Step 5: Push CHALLENGE alerts live to analyst dashboards ─────────
        if ("CHALLENGE".equals(decision.getStatus())) {
            messagingTemplate.convertAndSend("/topic/suspicious-transactions", record);
        }

        // ── Step 6: Async Kafka publish (does NOT block the response) ────────
        kafkaPublisher.publishAsync(request);

        long elapsed = System.currentTimeMillis() - start;
        log.info("txId={} userId={} amount={} riskScore={} status={} elapsed={}ms",
                txId, request.getUserId(), request.getAmount(),
                String.format("%.1f", riskScore), decision.getStatus(), elapsed);

        return ResponseEntity.ok(decision);
    }

    // ── Rule Engine ──────────────────────────────────────────────────────────

    private DecisionResponse applyRules(String txId, String userId, double riskScore) {
        if (riskScore > declineThreshold) {
            return new DecisionResponse(txId, userId, "DECLINED", "High Fraud Risk", riskScore);
        }
        if (riskScore > challengeThreshold) {
            return new DecisionResponse(txId, userId, "CHALLENGE", "Send OTP to user", riskScore);
        }
        return new DecisionResponse(txId, userId, "APPROVED", "Transaction approved", riskScore);
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private double parseDouble(String value, double defaultValue) {
        if (value == null || value.isBlank()) return defaultValue;
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
}
