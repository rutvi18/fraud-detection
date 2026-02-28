package com.fraud;

public class TransactionInfo {

    private String userId;
    private double amount;
    private int count;

    // Required by Flink for POJO serialization
    public TransactionInfo() {}

    // Used when parsing a raw transaction (count starts at 1)
    public TransactionInfo(String userId, double amount) {
        this.userId = userId;
        this.amount = amount;
        this.count = 1;
    }

    // Used by the reduce step when merging two windows
    public TransactionInfo(String userId, double amount, int count) {
        this.userId = userId;
        this.amount = amount;
        this.count = count;
    }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public double getAmount() { return amount; }
    public void setAmount(double amount) { this.amount = amount; }

    public int getCount() { return count; }
    public void setCount(int count) { this.count = count; }

    @Override
    public String toString() {
        return String.format("TransactionInfo{userId='%s', amount=%.2f, count=%d}", userId, amount, count);
    }
}
