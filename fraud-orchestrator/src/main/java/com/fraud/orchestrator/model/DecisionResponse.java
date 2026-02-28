package com.fraud.orchestrator.model;

public class DecisionResponse {
    private String transactionId;
    private String userId;
    private String status;   // APPROVED | CHALLENGE | DECLINED
    private String reason;
    private double riskScore;
    private long processedAt;

    public DecisionResponse() {}

    public DecisionResponse(String transactionId, String userId,
                            String status, String reason,
                            double riskScore) {
        this.transactionId = transactionId;
        this.userId = userId;
        this.status = status;
        this.reason = reason;
        this.riskScore = riskScore;
        this.processedAt = System.currentTimeMillis();
    }

    public String getTransactionId() { return transactionId; }
    public void setTransactionId(String transactionId) { this.transactionId = transactionId; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public double getRiskScore() { return riskScore; }
    public void setRiskScore(double riskScore) { this.riskScore = riskScore; }

    public long getProcessedAt() { return processedAt; }
    public void setProcessedAt(long processedAt) { this.processedAt = processedAt; }
}
