import pandas as pd
from xgboost import XGBClassifier
from sklearn.model_selection import train_test_split
from sklearn.metrics import classification_report, roc_auc_score

# 1. Load data
df = pd.read_csv("data/creditcard.csv")

# V1-V28 are PCA-anonymized features; Amount and Time are the raw fields
FEATURES = [f"V{i}" for i in range(1, 29)] + ["Amount", "Time"]
X = df[FEATURES]
y = df["Class"]

# 2. Split
X_train, X_test, y_train, y_test = train_test_split(
    X, y, test_size=0.2, random_state=42, stratify=y
)

# 3. Train
model = XGBClassifier(
    n_estimators=100,
    max_depth=4,
    learning_rate=0.1,
    scale_pos_weight=(y_train == 0).sum() / (y_train == 1).sum(),  # handles class imbalance
    use_label_encoder=False,
    eval_metric="logloss",
    random_state=42,
)
model.fit(X_train, y_train)

# 4. Evaluate
y_pred  = model.predict(X_test)
y_proba = model.predict_proba(X_test)[:, 1]

print(classification_report(y_test, y_pred, target_names=["legit", "fraud"]))
print(f"ROC-AUC: {roc_auc_score(y_test, y_proba):.4f}")

# 5. Save model
model.save_model("fraud_model.json")
print("Model saved to fraud_model.json")