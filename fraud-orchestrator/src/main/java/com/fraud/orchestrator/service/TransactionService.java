package com.fraud.orchestrator.service;

import com.fraud.orchestrator.model.TransactionRecord;
import com.fraud.orchestrator.repository.TransactionRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.sql.Timestamp;
import java.util.List;
import java.util.Set;

@Service
public class TransactionService {

    private static final Set<String> VALID_ANALYST_DECISIONS =
            Set.of("MANUAL_APPROVED", "CONFIRMED_FRAUD");

    private final TransactionRepository repository;

    public TransactionService(TransactionRepository repository) {
        this.repository = repository;
    }

    /** Persists a new transaction record immediately after the rule engine runs. */
    @Transactional
    public TransactionRecord save(TransactionRecord record) {
        return repository.save(record);
    }

    /**
     * Applies an analyst's manual decision to a CHALLENGE transaction.
     *
     * Validation rules:
     *   - Transaction must exist
     *   - Transaction must currently be in CHALLENGE status
     *   - Decision must be MANUAL_APPROVED or CONFIRMED_FRAUD
     */
    @Transactional
    public TransactionRecord submitDecision(String transactionId,
                                            String decision,
                                            String analystId) {

        // 1. Transaction must exist
        TransactionRecord record = repository.findById(transactionId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Transaction not found: " + transactionId));

        // 2. Only CHALLENGE rows are open for review
        if (!"CHALLENGE".equals(record.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Transaction " + transactionId + " cannot be reviewed — " +
                    "current status is '" + record.getStatus() + "' (expected CHALLENGE)");
        }

        // 3. Decision must be one of the accepted values
        if (!VALID_ANALYST_DECISIONS.contains(decision)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid decision '" + decision + "'. " +
                    "Accepted values: MANUAL_APPROVED, CONFIRMED_FRAUD");
        }

        // 4. Apply and persist
        record.setStatus(decision);
        record.setReviewedAt(new Timestamp(System.currentTimeMillis()));
        record.setReviewedBy(analystId);
        return repository.save(record);
    }

    /**
     * Returns all CHALLENGE transactions sorted by ML risk score descending,
     * so analysts see the most suspicious transactions at the top.
     */
    public List<TransactionRecord> getChallengeQueue() {
        return repository.findByStatusOrderByMlRiskScoreDesc("CHALLENGE");
    }
}
