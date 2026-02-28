package com.fraud.orchestrator.controller;

import com.fraud.orchestrator.model.AnalystDecisionRequest;
import com.fraud.orchestrator.model.TransactionRecord;
import com.fraud.orchestrator.service.TransactionService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/analyst")
public class AnalystController {

    private final TransactionService transactionService;

    public AnalystController(TransactionService transactionService) {
        this.transactionService = transactionService;
    }

    /**
     * POST /api/analyst/decision
     *
     * Called by the React frontend when an analyst clicks Approve or Confirm Fraud.
     * Validates the transaction is in CHALLENGE status before applying the decision.
     *
     * Request body:
     *   { "transactionId": "txn_998", "decision": "CONFIRMED_FRAUD", "analystId": "emp_04" }
     *
     * Response: the updated TransactionRecord (with reviewedAt and reviewedBy populated).
     * Errors: 404 if not found, 409 if not in CHALLENGE status, 400 if invalid decision.
     */
    @PostMapping("/decision")
    public ResponseEntity<TransactionRecord> submitDecision(
            @RequestBody AnalystDecisionRequest request) {

        TransactionRecord updated = transactionService.submitDecision(
                request.getTransactionId(),
                request.getDecision(),
                request.getAnalystId());

        return ResponseEntity.ok(updated);
    }

    /**
     * GET /api/analyst/queue
     *
     * Returns all transactions currently in CHALLENGE status, sorted by ML risk
     * score descending so the most suspicious appear first in the analyst dashboard.
     */
    @GetMapping("/queue")
    public ResponseEntity<List<TransactionRecord>> getQueue() {
        return ResponseEntity.ok(transactionService.getChallengeQueue());
    }
}
