package com.fraud.orchestrator.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Maps to the TransactionFeatures Pydantic model in ml_api.py.
 * V1-V28 are PCA-anonymized credit-card features; Amount and Time are raw.
 *
 * In this orchestrator we proxy available signals into a few V fields:
 *   V1 = normalised total_spent_1min from Redis (÷ 10 000)
 *   V2 = normalised tx_count_1min from Redis   (÷ 100)
 *   V3-V28 = 0.0 (unknown at runtime)
 */
public class MlPredictRequest {

    @JsonProperty("V1")  private double v1;
    @JsonProperty("V2")  private double v2;
    @JsonProperty("V3")  private double v3;
    @JsonProperty("V4")  private double v4;
    @JsonProperty("V5")  private double v5;
    @JsonProperty("V6")  private double v6;
    @JsonProperty("V7")  private double v7;
    @JsonProperty("V8")  private double v8;
    @JsonProperty("V9")  private double v9;
    @JsonProperty("V10") private double v10;
    @JsonProperty("V11") private double v11;
    @JsonProperty("V12") private double v12;
    @JsonProperty("V13") private double v13;
    @JsonProperty("V14") private double v14;
    @JsonProperty("V15") private double v15;
    @JsonProperty("V16") private double v16;
    @JsonProperty("V17") private double v17;
    @JsonProperty("V18") private double v18;
    @JsonProperty("V19") private double v19;
    @JsonProperty("V20") private double v20;
    @JsonProperty("V21") private double v21;
    @JsonProperty("V22") private double v22;
    @JsonProperty("V23") private double v23;
    @JsonProperty("V24") private double v24;
    @JsonProperty("V25") private double v25;
    @JsonProperty("V26") private double v26;
    @JsonProperty("V27") private double v27;
    @JsonProperty("V28") private double v28;

    @JsonProperty("Amount") private double amount;
    @JsonProperty("Time")   private double time;

    public MlPredictRequest() {}

    /** Velocity-proxy path — used when real card features are unavailable. */
    public static MlPredictRequest from(double totalSpent1min,
                                        double txCount1min,
                                        double amount,
                                        long timestampMs) {
        MlPredictRequest r = new MlPredictRequest();
        r.v1 = totalSpent1min / 10_000.0;
        r.v2 = txCount1min    / 100.0;
        r.amount = amount;
        r.time = (timestampMs % 86_400_000L) / 1000.0;
        return r;
    }

    /**
     * Real-features path — used when the caller supplies actual V1-V28 PCA features
     * (e.g. from a payment gateway or a test seed script).
     * v must be a double[28] ordered V1 … V28.
     */
    public static MlPredictRequest fromRealFeatures(double[] v, double amount, long timestampMs) {
        MlPredictRequest r = new MlPredictRequest();
        r.v1  = v[0];  r.v2  = v[1];  r.v3  = v[2];  r.v4  = v[3];
        r.v5  = v[4];  r.v6  = v[5];  r.v7  = v[6];  r.v8  = v[7];
        r.v9  = v[8];  r.v10 = v[9];  r.v11 = v[10]; r.v12 = v[11];
        r.v13 = v[12]; r.v14 = v[13]; r.v15 = v[14]; r.v16 = v[15];
        r.v17 = v[16]; r.v18 = v[17]; r.v19 = v[18]; r.v20 = v[19];
        r.v21 = v[20]; r.v22 = v[21]; r.v23 = v[22]; r.v24 = v[23];
        r.v25 = v[24]; r.v26 = v[25]; r.v27 = v[26]; r.v28 = v[27];
        r.amount = amount;
        r.time = (timestampMs % 86_400_000L) / 1000.0;
        return r;
    }

    // ---- getters / setters ----

    public double getV1()  { return v1;  } public void setV1(double v)  { v1  = v; }
    public double getV2()  { return v2;  } public void setV2(double v)  { v2  = v; }
    public double getV3()  { return v3;  } public void setV3(double v)  { v3  = v; }
    public double getV4()  { return v4;  } public void setV4(double v)  { v4  = v; }
    public double getV5()  { return v5;  } public void setV5(double v)  { v5  = v; }
    public double getV6()  { return v6;  } public void setV6(double v)  { v6  = v; }
    public double getV7()  { return v7;  } public void setV7(double v)  { v7  = v; }
    public double getV8()  { return v8;  } public void setV8(double v)  { v8  = v; }
    public double getV9()  { return v9;  } public void setV9(double v)  { v9  = v; }
    public double getV10() { return v10; } public void setV10(double v) { v10 = v; }
    public double getV11() { return v11; } public void setV11(double v) { v11 = v; }
    public double getV12() { return v12; } public void setV12(double v) { v12 = v; }
    public double getV13() { return v13; } public void setV13(double v) { v13 = v; }
    public double getV14() { return v14; } public void setV14(double v) { v14 = v; }
    public double getV15() { return v15; } public void setV15(double v) { v15 = v; }
    public double getV16() { return v16; } public void setV16(double v) { v16 = v; }
    public double getV17() { return v17; } public void setV17(double v) { v17 = v; }
    public double getV18() { return v18; } public void setV18(double v) { v18 = v; }
    public double getV19() { return v19; } public void setV19(double v) { v19 = v; }
    public double getV20() { return v20; } public void setV20(double v) { v20 = v; }
    public double getV21() { return v21; } public void setV21(double v) { v21 = v; }
    public double getV22() { return v22; } public void setV22(double v) { v22 = v; }
    public double getV23() { return v23; } public void setV23(double v) { v23 = v; }
    public double getV24() { return v24; } public void setV24(double v) { v24 = v; }
    public double getV25() { return v25; } public void setV25(double v) { v25 = v; }
    public double getV26() { return v26; } public void setV26(double v) { v26 = v; }
    public double getV27() { return v27; } public void setV27(double v) { v27 = v; }
    public double getV28() { return v28; } public void setV28(double v) { v28 = v; }

    public double getAmount() { return amount; } public void setAmount(double v) { amount = v; }
    public double getTime()   { return time;   } public void setTime(double v)   { time   = v; }
}
