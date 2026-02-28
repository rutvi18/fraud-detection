package com.fraud.orchestrator.model;

import com.fasterxml.jackson.annotation.JsonProperty;

public class TransactionRequest {
    private String userId;
    private double amount;
    private String merchantId;
    private long timestamp;

    /**
     * Optional: 28 real PCA card features (V1-V28).
     * When provided by the caller (e.g. seed script, payment gateway),
     * the orchestrator passes them directly to the ML model instead of
     * using the Redis velocity proxy. Leave null for the normal flow.
     */
    @JsonProperty("vFeatures")
    private double[] vFeatures;

    public TransactionRequest() {}

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public double getAmount() { return amount; }
    public void setAmount(double amount) { this.amount = amount; }

    public String getMerchantId() { return merchantId; }
    public void setMerchantId(String merchantId) { this.merchantId = merchantId; }

    public long getTimestamp() { return timestamp; }
    public void setTimestamp(long timestamp) { this.timestamp = timestamp; }

    public double[] getVFeatures() { return vFeatures; }
    public void setVFeatures(double[] vFeatures) { this.vFeatures = vFeatures; }

    /** True when the caller supplied all 28 V-features. */
    public boolean hasRealFeatures() {
        return vFeatures != null && vFeatures.length == 28;
    }
}
