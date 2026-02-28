package com.fraud.orchestrator.model;

import jakarta.persistence.*;
import java.sql.Timestamp;

/**
 * Persistent audit record for every transaction that passes through the orchestrator.
 *
 * Lifecycle of the 'status' column:
 *   APPROVED        – rule engine approved automatically
 *   DECLINED        – rule engine declined automatically (risk > 90)
 *   CHALLENGE       – rule engine flagged for manual review (risk 70-90)
 *   MANUAL_APPROVED – analyst reviewed a CHALLENGE and approved it
 *   CONFIRMED_FRAUD – analyst reviewed a CHALLENGE and confirmed fraud
 */
@Entity
@Table(name = "transactions")
public class TransactionRecord {

    @Id
    @Column(name = "transaction_id", nullable = false, updatable = false)
    private String transactionId;

    @Column(name = "user_id", nullable = false)
    private String userId;

    @Column(nullable = false)
    private double amount;

    @Column(name = "merchant_id")
    private String merchantId;

    @Column(name = "ml_risk_score", nullable = false)
    private double mlRiskScore;

    /**
     * One of: APPROVED, DECLINED, CHALLENGE, MANUAL_APPROVED, CONFIRMED_FRAUD
     */
    @Column(nullable = false)
    private String status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Timestamp createdAt;

    /** Null until an analyst reviews the transaction. */
    @Column(name = "reviewed_at")
    private Timestamp reviewedAt;

    /** Analyst employee ID. Null until reviewed. */
    @Column(name = "reviewed_by")
    private String reviewedBy;

    public TransactionRecord() {}

    // ---- getters / setters ----

    public String getTransactionId() { return transactionId; }
    public void setTransactionId(String transactionId) { this.transactionId = transactionId; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public double getAmount() { return amount; }
    public void setAmount(double amount) { this.amount = amount; }

    public String getMerchantId() { return merchantId; }
    public void setMerchantId(String merchantId) { this.merchantId = merchantId; }

    public double getMlRiskScore() { return mlRiskScore; }
    public void setMlRiskScore(double mlRiskScore) { this.mlRiskScore = mlRiskScore; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Timestamp getCreatedAt() { return createdAt; }
    public void setCreatedAt(Timestamp createdAt) { this.createdAt = createdAt; }

    public Timestamp getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(Timestamp reviewedAt) { this.reviewedAt = reviewedAt; }

    public String getReviewedBy() { return reviewedBy; }
    public void setReviewedBy(String reviewedBy) { this.reviewedBy = reviewedBy; }
}
