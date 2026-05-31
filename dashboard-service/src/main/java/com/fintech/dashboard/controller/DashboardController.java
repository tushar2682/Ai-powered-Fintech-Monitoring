package com.fintech.dashboard.controller;

import com.fintech.dashboard.entity.FraudAlertEntity;
import com.fintech.dashboard.entity.TransactionEntity;
import com.fintech.dashboard.repository.FraudAlertRepository;
import com.fintech.dashboard.repository.TransactionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/dashboard")
@CrossOrigin(origins = "*")
public class DashboardController {

    private final TransactionRepository transactionRepository;
    private final FraudAlertRepository fraudAlertRepository;

    @Autowired
    public DashboardController(TransactionRepository transactionRepository, FraudAlertRepository fraudAlertRepository) {
        this.transactionRepository = transactionRepository;
        this.fraudAlertRepository = fraudAlertRepository;
    }

    @GetMapping("/transactions")
    public List<TransactionEntity> getLastTransactions() {
        return transactionRepository.findAll(Sort.by(Sort.Direction.DESC, "timestamp"));
    }

    @GetMapping("/alerts")
    public List<FraudAlertEntity> getLastAlerts() {
        return fraudAlertRepository.findAll(Sort.by(Sort.Direction.DESC, "alertTimestamp"));
    }

    @GetMapping("/metrics")
    public Map<String, Object> getMetrics() {
        long totalCount = transactionRepository.count();
        long fraudCount = fraudAlertRepository.count();
        double fraudRate = totalCount == 0 ? 0.0 : ((double) fraudCount / totalCount) * 100.0;
        
        double totalVolume = transactionRepository.findAll().stream()
                .mapToDouble(TransactionEntity::getAmount)
                .sum();

        Map<String, Object> metrics = new HashMap<>();
        metrics.put("totalTransactions", totalCount);
        metrics.put("fraudTransactions", fraudCount);
        metrics.put("fraudRate", Double.parseDouble(String.format("%.2f", fraudRate)));
        metrics.put("totalVolume", Double.parseDouble(String.format("%.2f", totalVolume)));
        return metrics;
    }

    @PostMapping("/reset")
    public Map<String, String> resetData() {
        transactionRepository.deleteAll();
        fraudAlertRepository.deleteAll();
        Map<String, String> response = new HashMap<>();
        response.put("status", "SUCCESS");
        response.put("message", "Database logs cleared successfully.");
        return response;
    }
}
