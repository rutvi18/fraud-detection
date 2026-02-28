package com.fraud.orchestrator.model;

import com.fasterxml.jackson.annotation.JsonProperty;

public class MlPredictResponse {

    @JsonProperty("risk_score")
    private double riskScore;

    @JsonProperty("is_fraud")
    private boolean isFraud;

    public MlPredictResponse() {}

    public double getRiskScore() { return riskScore; }
    public void setRiskScore(double riskScore) { this.riskScore = riskScore; }

    public boolean isFraud() { return isFraud; }
    public void setFraud(boolean fraud) { isFraud = fraud; }
}
