package com.fraud.orchestrator.service;

import com.fraud.orchestrator.model.MlPredictRequest;
import com.fraud.orchestrator.model.MlPredictResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

@Service
public class MlApiService {

    private static final Logger log = LoggerFactory.getLogger(MlApiService.class);

    private final RestTemplate restTemplate;
    private final String mlApiUrl;

    public MlApiService(RestTemplate restTemplate,
                        @Value("${ml.api.url}") String mlApiUrl) {
        this.restTemplate = restTemplate;
        this.mlApiUrl = mlApiUrl;
    }

    /**
     * Calls POST /predict on the FastAPI ML server.
     * Returns a default safe response (risk_score=0) if the call fails,
     * so a transient ML outage does not block all payments.
     */
    public MlPredictResponse predict(MlPredictRequest request) {
        try {
            MlPredictResponse response =
                    restTemplate.postForObject(mlApiUrl, request, MlPredictResponse.class);
            return response != null ? response : safeDefault();
        } catch (Exception e) {
            log.error("ML API call failed, falling back to risk_score=0: {}", e.getMessage());
            return safeDefault();
        }
    }

    private MlPredictResponse safeDefault() {
        MlPredictResponse r = new MlPredictResponse();
        r.setRiskScore(0.0);
        r.setFraud(false);
        return r;
    }
}
