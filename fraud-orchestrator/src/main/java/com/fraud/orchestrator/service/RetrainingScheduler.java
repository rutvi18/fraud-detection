package com.fraud.orchestrator.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.io.BufferedReader;
import java.io.InputStreamReader;

@Component
public class RetrainingScheduler {

    private static final Logger log = LoggerFactory.getLogger(RetrainingScheduler.class);

    private final RestTemplate restTemplate;

    @Value("${ml.api.url}")
    private String mlApiUrl;

    @Value("${retraining.script.path}")
    private String scriptPath;

    @Value("${retraining.python.interpreter}")
    private String pythonInterpreter;

    public RetrainingScheduler(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    /**
     * Runs every Sunday at 02:00 AM.
     *
     * Flow:
     *   1. Execute the Python retraining script.
     *   2. The script exits 0  → new model is better → hot-swap it in FastAPI.
     *      The script exits 1  → new model is not better → keep current model.
     *      The script exits 0 with "Not enough data" → nothing to do.
     */
    @Scheduled(cron = "0 0 2 * * SUN")
    public void runWeeklyRetraining() {
        log.info("=== Weekly retraining job started ===");
        try {
            int exitCode = runPythonScript();

            if (exitCode == 0) {
                log.info("Retraining produced a better model — hot-swapping...");
                hotSwapModel();
            } else {
                log.info("Retraining completed: new model was not better. Current model retained.");
            }
        } catch (Exception e) {
            log.error("Retraining job failed: {}", e.getMessage(), e);
        }
        log.info("=== Weekly retraining job finished ===");
    }

    private int runPythonScript() throws Exception {
        ProcessBuilder pb = new ProcessBuilder(pythonInterpreter, scriptPath)
                .redirectErrorStream(true);   // merge stderr into stdout

        Process process = pb.start();

        // Stream and log all script output in real time
        try (BufferedReader reader =
                     new BufferedReader(new InputStreamReader(process.getInputStream()))) {
            reader.lines().forEach(line -> log.info("[retrain.py] {}", line));
        }

        return process.waitFor();
    }

    /**
     * Calls POST /admin/reload-model on the FastAPI server.
     * FastAPI loads the new fraud_model.json into memory without restarting.
     */
    private void hotSwapModel() {
        String reloadUrl = mlApiUrl.replace("/predict", "/admin/reload-model");
        try {
            restTemplate.postForObject(reloadUrl, null, String.class);
            log.info("Model hot-swapped successfully at {}", reloadUrl);
        } catch (Exception e) {
            log.error("Hot-swap call to {} failed: {}", reloadUrl, e.getMessage());
        }
    }
}
