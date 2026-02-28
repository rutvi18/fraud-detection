package com.fraud.orchestrator.repository;

import com.fraud.orchestrator.model.TransactionRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TransactionRepository extends JpaRepository<TransactionRecord, String> {

    /**
     * Returns all transactions with the given status, sorted so the highest-risk
     * transactions appear first — letting analysts triage by urgency.
     */
    List<TransactionRecord> findByStatusOrderByMlRiskScoreDesc(String status);
}
