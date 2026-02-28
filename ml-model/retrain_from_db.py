"""
Weekly model retraining job — Phase 7 MLOps.

Pulls human-verified labels from Postgres, adds them to the original
Kaggle dataset, retrains XGBoost, and replaces fraud_model.json only if
the new model beats the current one on a held-out test set.

Exit codes:
  0  — new model deployed (or not enough data to retrain yet)
  1  — new model was not better; current model retained
"""

import os
import sys

import numpy as np
import pandas as pd
import psycopg2
from sklearn.metrics import roc_auc_score
from sklearn.model_selection import train_test_split
from xgboost import XGBClassifier

# ── Config (override via environment variables) ─────────────────────────────

DB_URL       = os.getenv("FRAUD_DB_URL",
                         "postgresql://fraud_user:fraud_pass@localhost:5432/fraud_db")
MODEL_PATH   = os.path.join(os.path.dirname(__file__), "fraud_model.json")
DATA_PATH    = os.path.join(os.path.dirname(__file__), "data", "creditcard.csv")
FEATURE_COLS = [f"V{i}" for i in range(1, 29)] + ["Amount", "Time"]
MIN_SAMPLES  = 50   # skip retraining if fewer verified samples exist


# ── Helpers ──────────────────────────────────────────────────────────────────

def fetch_verified_labels() -> pd.DataFrame:
    """
    Pull analyst-confirmed transactions from Postgres.
    CONFIRMED_FRAUD  → label 1 (true fraud)
    MANUAL_APPROVED  → label 0 (confirmed legitimate, i.e. false positive)
    """
    conn = psycopg2.connect(DB_URL)
    df = pd.read_sql(
        """
        SELECT amount,
               CASE WHEN status = 'CONFIRMED_FRAUD' THEN 1 ELSE 0 END AS label
        FROM   transactions
        WHERE  status IN ('CONFIRMED_FRAUD', 'MANUAL_APPROVED')
        """,
        conn,
    )
    conn.close()
    return df


def build_new_features(df_verified: pd.DataFrame) -> tuple[pd.DataFrame, pd.Series]:
    """
    Create feature rows for the verified data.
    Only Amount is known at orchestrator level; V1-V28 and Time default to 0.
    """
    X = pd.DataFrame(0.0, index=df_verified.index, columns=FEATURE_COLS)
    X["Amount"] = df_verified["amount"].values
    y = df_verified["label"].reset_index(drop=True)
    return X, y


def evaluate(model: XGBClassifier, X_test: pd.DataFrame, y_test: pd.Series) -> float:
    proba = model.predict_proba(X_test)[:, 1]
    return roc_auc_score(y_test, proba)


# ── Main ─────────────────────────────────────────────────────────────────────

def main() -> None:
    print("=== Fraud Model Retraining ===")

    # 1. Fetch human-verified labels
    df_verified = fetch_verified_labels()
    print(f"Verified samples from Postgres: {len(df_verified)}")

    if len(df_verified) < MIN_SAMPLES:
        print(f"Not enough verified data ({len(df_verified)} < {MIN_SAMPLES}). Skipping.")
        sys.exit(0)

    # 2. Load original Kaggle training data
    df_orig = pd.read_csv(DATA_PATH)
    X_orig  = df_orig[FEATURE_COLS]
    y_orig  = df_orig["Class"]

    # 3. Build synthetic feature rows for new verified data
    X_new, y_new = build_new_features(df_verified)

    # 4. Combine datasets
    X = pd.concat([X_orig, X_new], ignore_index=True)
    y = pd.concat([y_orig, y_new], ignore_index=True)

    # 5. Train / test split (stratified to preserve fraud ratio)
    X_train, X_test, y_train, y_test = train_test_split(
        X, y, test_size=0.2, random_state=42, stratify=y
    )

    # 6. Benchmark: current production model
    current_model = XGBClassifier()
    current_model.load_model(MODEL_PATH)
    current_auc = evaluate(current_model, X_test, y_test)
    print(f"Current model  AUC: {current_auc:.4f}")

    # 7. Train candidate model
    scale_pos_weight = (y_train == 0).sum() / max((y_train == 1).sum(), 1)
    candidate = XGBClassifier(
        n_estimators=100,
        max_depth=4,
        scale_pos_weight=scale_pos_weight,
        eval_metric="logloss",
    )
    candidate.fit(X_train, y_train)
    candidate_auc = evaluate(candidate, X_test, y_test)
    print(f"Candidate model AUC: {candidate_auc:.4f}")

    # 8. Champion / challenger gate
    if candidate_auc > current_auc:
        candidate.save_model(MODEL_PATH)
        print(f"Deployed: AUC improved {current_auc:.4f} → {candidate_auc:.4f}")
        sys.exit(0)
    else:
        print(f"Kept current model: candidate ({candidate_auc:.4f}) not better.")
        sys.exit(1)


if __name__ == "__main__":
    main()
