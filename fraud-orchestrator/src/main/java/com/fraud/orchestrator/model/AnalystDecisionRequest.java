package com.fraud.orchestrator.model;

public class AnalystDecisionRequest {

    private String transactionId;

    /** Must be one of: MANUAL_APPROVED, CONFIRMED_FRAUD */
    private String decision;

    private String analystId;

    public AnalystDecisionRequest() {}

    public String getTransactionId() { return transactionId; }
    public void setTransactionId(String transactionId) { this.transactionId = transactionId; }

    public String getDecision() { return decision; }
    public void setDecision(String decision) { this.decision = decision; }

    public String getAnalystId() { return analystId; }
    public void setAnalystId(String analystId) { this.analystId = analystId; }
}
