FROM python:3.11-slim

WORKDIR /app

COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt

# Copy model file and API server
COPY ml_api.py fraud_model.json ./

# Cloud Run injects $PORT at runtime (default 8080)
CMD ["sh", "-c", "uvicorn ml_api:app --host 0.0.0.0 --port ${PORT:-8080}"]
