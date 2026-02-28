"""
Fraud Dashboard Seed Script
============================
Reads real transactions from creditcard.csv, scores each one against the
ML API, then sends the interesting ones (score > 50) through the full
Spring Boot orchestrator — which saves them to Postgres AND pushes
CHALLENGE ones live to the React dashboard via WebSocket.

Usage:
    python seed_fraud_test.py

Requirements: requests  (pip install requests)
"""

import random
import time

import pandas as pd
import requests

ML_API        = "http://localhost:8000/predict"
ORCHESTRATOR  = "http://localhost:8080/api/v1/process-transaction"
DATA_PATH     = "data/creditcard.csv"
FEATURE_COLS  = [f"V{i}" for i in range(1, 29)]
USER_IDS      = [f"user_{i}" for i in range(1, 21)]
MERCHANTS     = ["Amazon", "Apple", "Shell", "Walmart", "BestBuy"]

# How many transactions to inject into each bucket
TARGET_CHALLENGE = 8   # score 70-90 — appear in analyst queue
TARGET_DECLINED  = 4   # score >90   — auto-declined


def score_row(row) -> float:
    payload = {f"V{i}": row[f"V{i}"] for i in range(1, 29)}
    payload["Amount"] = row["Amount"]
    payload["Time"]   = row["Time"]
    resp = requests.post(ML_API, json=payload, timeout=5)
    return resp.json()["risk_score"]


def send_to_orchestrator(row, score: float) -> dict:
    payload = {
        "userId":     random.choice(USER_IDS),
        "amount":     round(float(row["Amount"]), 2),
        "merchantId": random.choice(MERCHANTS),
        "timestamp":  int(time.time() * 1000),
        # Pass the real V1-V28 features so the model scores them correctly
        "vFeatures":  [float(row[f"V{i}"]) for i in range(1, 29)],
    }
    resp = requests.post(ORCHESTRATOR, json=payload, timeout=10)
    return resp.json()


def main():
    print("Loading dataset …")
    df = pd.read_csv(DATA_PATH)

    fraud_rows = df[df["Class"] == 1].copy()
    legit_rows = df[df["Class"] == 0].copy()

    # ── 1. Pre-score a sample of fraud rows against the ML API ───────────────
    print(f"Pre-scoring {min(80, len(fraud_rows))} fraud rows …")
    sample = fraud_rows.sample(min(80, len(fraud_rows)), random_state=42)

    challenges, declines = [], []
    for _, row in sample.iterrows():
        s = score_row(row)
        if 70 <= s <= 90:
            challenges.append((row, s))
        elif s > 90:
            declines.append((row, s))

    # ── 2. If not enough CHALLENGEs, also sample some non-fraud high-risk rows
    if len(challenges) < TARGET_CHALLENGE:
        print("Not enough natural CHALLENGEs — sampling high-risk legit rows …")
        legit_sample = legit_rows.sample(min(200, len(legit_rows)), random_state=7)
        for _, row in legit_sample.iterrows():
            if len(challenges) >= TARGET_CHALLENGE:
                break
            s = score_row(row)
            if 70 <= s <= 90:
                challenges.append((row, s))

    print(f"\nFound {len(challenges)} CHALLENGE candidates, {len(declines)} DECLINE candidates")

    to_send = (
        challenges[:TARGET_CHALLENGE] +
        declines[:TARGET_DECLINED]
    )

    if not to_send:
        print("\n⚠  No scoreable rows found — is the ML API running on :8000?")
        return

    # ── 3. Fire each through the orchestrator ─────────────────────────────────
    print(f"\nSending {len(to_send)} transactions through the orchestrator …\n")
    print(f"{'ML score':>10}  {'Decision':<12}  {'Reason'}")
    print("-" * 50)

    for row, score in to_send:
        try:
            result = send_to_orchestrator(row, score)
            status = result.get("status", "?")
            reason = result.get("reason", "")
            actual_score = result.get("riskScore", score)
            print(f"{actual_score:>10.1f}  {status:<12}  {reason}")
            time.sleep(0.3)   # small delay so WebSocket toasts appear one by one
        except requests.RequestException as e:
            print(f"  ERROR: {e}")

    print("\nDone! Check your React dashboard at http://localhost:3000")
    print("CHALLENGE transactions should be visible in the analyst queue.")


if __name__ == "__main__":
    main()
