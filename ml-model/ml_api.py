"""
Fraud Detection Model API
Loads fraud_model.json and serves predictions via POST /predict.
Expected to be called by the Flink/Java backend after Redis feature enrichment.
"""

from contextlib import asynccontextmanager

import numpy as np
import xgboost as xgb
from fastapi import FastAPI, HTTPException
from pydantic import BaseModel

# Features must match exactly what train.py used
FEATURES = [f"V{i}" for i in range(1, 29)] + ["Amount", "Time"]

model = xgb.XGBClassifier()


@asynccontextmanager
async def lifespan(app: FastAPI):
    """Load the model once at startup; release on shutdown."""
    try:
        model.load_model("fraud_model.json")
        print("fraud_model.json loaded successfully.")
    except Exception as e:
        raise RuntimeError(f"Failed to load fraud_model.json: {e}")
    yield
    # Nothing to clean up for an in-memory model


app = FastAPI(
    title="Fraud Detection API",
    description="XGBoost-based fraud scoring. Returns a risk_score from 0–100.",
    version="1.0.0",
    lifespan=lifespan,
)


# ---------------------------------------------------------------------------
# Request / Response schemas
# ---------------------------------------------------------------------------

class TransactionFeatures(BaseModel):
    """
    The 30 features the model was trained on (Kaggle Credit Card Fraud dataset).
    V1-V28 are PCA-anonymized; Amount and Time are raw.
    These values are expected to be assembled by the Flink/Redis enrichment layer
    before calling this API.
    """

    V1: float
    V2: float
    V3: float
    V4: float
    V5: float
    V6: float
    V7: float
    V8: float
    V9: float
    V10: float
    V11: float
    V12: float
    V13: float
    V14: float
    V15: float
    V16: float
    V17: float
    V18: float
    V19: float
    V20: float
    V21: float
    V22: float
    V23: float
    V24: float
    V25: float
    V26: float
    V27: float
    V28: float
    Amount: float
    Time: float


class PredictionResponse(BaseModel):
    risk_score: float   # 0.0 – 100.0  (fraud probability × 100)
    is_fraud: bool      # True when risk_score >= 50


# ---------------------------------------------------------------------------
# Endpoints
# ---------------------------------------------------------------------------

@app.get("/health", tags=["ops"])
def health():
    """Liveness check — returns 200 when the model is loaded and ready."""
    return {"status": "ok"}


@app.post("/admin/reload-model", tags=["ops"])
async def reload_model():
    """
    Hot-swap the XGBoost model without restarting the server.
    Called by the Spring Boot RetrainingScheduler after a successful retrain.
    Replaces the in-memory model with the updated fraud_model.json atomically.
    """
    global model
    try:
        new_model = xgb.XGBClassifier()
        new_model.load_model("fraud_model.json")
        model = new_model  # CPython reference assignment is atomic
        print("Model hot-swapped successfully.")
        return {"status": "reloaded"}
    except Exception as e:
        raise HTTPException(status_code=500, detail=f"Reload failed: {e}")


@app.post("/predict", response_model=PredictionResponse, tags=["inference"])
def predict(tx: TransactionFeatures):
    """
    Score a single transaction.

    Returns:
    - **risk_score**: fraud probability expressed as 0–100 (e.g. 87.5 means 87.5 % likely fraud)
    - **is_fraud**: convenience boolean flag (risk_score >= 50)
    """
    # Build feature vector in the same column order used during training
    feature_vector = np.array([[getattr(tx, f) for f in FEATURES]])

    try:
        proba = model.predict_proba(feature_vector)[0][1]
    except Exception as e:
        raise HTTPException(status_code=500, detail=f"Model inference failed: {e}")

    risk_score = round(float(proba) * 100, 2)
    return PredictionResponse(risk_score=risk_score, is_fraud=risk_score >= 50.0)
