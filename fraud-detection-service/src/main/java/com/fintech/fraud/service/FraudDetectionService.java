package com.fintech.fraud.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fintech.shared.dto.FraudAlert;
import com.fintech.shared.dto.Transaction;
import com.fintech.shared.dto.TransactionStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class FraudDetectionService {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    
    // In-memory states for rolling rule assessments
    private final Map<String, List<Long>> cardVelocityMap = new ConcurrentHashMap<>();
    private final Map<String, LastLocationInfo> cardLocationMap = new ConcurrentHashMap<>();

    private static final String TOPIC_MONITORED = "transactions-monitored";
    private static final String TOPIC_ALERTS = "fraud-alerts";

    @Autowired
    public FraudDetectionService(KafkaTemplate<String, String> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = new ObjectMapper();
    }

    @KafkaListener(topics = "transactions-raw", groupId = "fraud-detection-group")
    public void evaluateTransaction(String message) {
        try {
            Transaction transaction = objectMapper.readValue(message, Transaction.class);
            System.out.println("Fraud Detection Service analyzing: " + transaction.getTransactionId());

            List<String> triggeredRules = new ArrayList<>();
            long currentTime = transaction.getTimestamp();
            String cardNumber = transaction.getCardNumber();

            // 1. Velocity Rule Check (rolling 10s window)
            List<Long> timestamps = cardVelocityMap.computeIfAbsent(cardNumber, k -> new ArrayList<>());
            synchronized (timestamps) {
                // Keep timestamps only from the last 10 seconds
                timestamps.removeIf(t -> (currentTime - t) > 10000);
                timestamps.add(currentTime);
                if (timestamps.size() > 3) {
                    triggeredRules.add("VELOCITY_LIMIT_EXCEEDED (" + timestamps.size() + " swipes in 10s)");
                }
            }

            // 2. Impossible Travel Rule Check (rolling 5m window)
            LastLocationInfo lastLoc = cardLocationMap.get(cardNumber);
            if (lastLoc != null) {
                long timeDiff = currentTime - lastLoc.timestamp;
                // If location is different, and time difference is less than 5 minutes (300,000 ms)
                if (!lastLoc.location.equalsIgnoreCase(transaction.getLocation()) && timeDiff < 300000) {
                    triggeredRules.add("IMPOSSIBLE_TRAVEL (" + lastLoc.location + " to " 
                                       + transaction.getLocation() + " in " + (timeDiff / 1000) + "s)");
                }
            }
            // Update last location
            cardLocationMap.put(cardNumber, new LastLocationInfo(transaction.getLocation(), currentTime));

            // 3. Mock AI Model Classification
            double aiScore = calculateMockAiScore(transaction);

            // 4. Decision Processing
            boolean isFraudulent = !triggeredRules.isEmpty() || aiScore >= 0.70;
            
            if (isFraudulent) {
                transaction.setStatus(TransactionStatus.FLAGGED);
                
                // Risk score takes the maximum of the AI score or rule-based overrides
                double finalScore = aiScore;
                if (triggeredRules.stream().anyMatch(r -> r.contains("VELOCITY"))) {
                    finalScore = Math.max(finalScore, 0.85);
                }
                if (triggeredRules.stream().anyMatch(r -> r.contains("TRAVEL"))) {
                    finalScore = Math.max(finalScore, 0.92);
                }
                transaction.setFraudScore(finalScore);
                
                String reason = String.join("; ", triggeredRules);
                if (aiScore >= 0.70) {
                    reason = (reason.isEmpty() ? "" : reason + "; ") + "AI_HEURISTICS_SUSPICIOUS (Risk Score " + String.format("%.2f", aiScore) + ")";
                }
                transaction.setFailureReason(reason);

                // Publish Monitored Transaction
                kafkaTemplate.send(TOPIC_MONITORED, transaction.getTransactionId(), objectMapper.writeValueAsString(transaction));

                // Formulate and Publish Fraud Alert
                String recommendedAction = "Freeze Card immediately and notify client.";
                if (triggeredRules.stream().anyMatch(r -> r.contains("VELOCITY"))) {
                    recommendedAction = "Temporary block card. Send OTP verification.";
                } else if (aiScore >= 0.70 && aiScore < 0.85) {
                    recommendedAction = "Queue transaction for manual agent review.";
                }

                FraudAlert alert = new FraudAlert(
                    UUID.randomUUID().toString(),
                    transaction,
                    triggeredRules.isEmpty() ? List.of("AI_ANOMALY") : triggeredRules,
                    finalScore,
                    System.currentTimeMillis(),
                    recommendedAction
                );
                
                System.out.println("Publishing Fraud Alert to " + TOPIC_ALERTS + " - Risk: " + finalScore);
                kafkaTemplate.send(TOPIC_ALERTS, alert.getAlertId(), objectMapper.writeValueAsString(alert));

            } else {
                // Legitimate transaction
                transaction.setStatus(TransactionStatus.APPROVED);
                transaction.setFraudScore(aiScore);
                transaction.setFailureReason(null);
                
                // Publish Monitored Transaction
                kafkaTemplate.send(TOPIC_MONITORED, transaction.getTransactionId(), objectMapper.writeValueAsString(transaction));
            }

        } catch (Exception e) {
            System.err.println("Error processing message in Fraud Detection Service: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private double calculateMockAiScore(Transaction tx) {
        double score = 0.10; // Baseline transaction risk

        // 1. Amount factor (large values are higher risk)
        if (tx.getAmount() > 1000.00 && tx.getAmount() <= 5000.00) {
            score += 0.25;
        } else if (tx.getAmount() > 5000.00) {
            score += 0.65;
        }

        // 2. High-risk merchant categories
        String merchant = tx.getMerchant().toLowerCase();
        if (merchant.contains("crypto") || merchant.contains("coin") || merchant.contains("gold") ||
            merchant.contains("casino") || merchant.contains("luxury") || merchant.contains("transfer")) {
            score += 0.20;
        }

        // 3. Location factor
        String loc = tx.getLocation().toLowerCase();
        if (loc.contains("seychelles") || loc.contains("cayman") || loc.contains("nigeria") || loc.contains("bahamas")) {
            score += 0.25;
        }

        // Add minor randomized variation (+/- 5%) to simulate AI probability density jitter
        double jitter = (Math.random() * 0.10) - 0.05;
        score += jitter;

        // Clip to range [0.0, 1.0]
        return Math.max(0.0, Math.min(1.0, score));
    }

    public Map<String, List<Long>> getCardVelocityMap() {
        return cardVelocityMap;
    }

    public Map<String, LastLocationInfo> getCardLocationMap() {
        return cardLocationMap;
    }

    // Helper static class to record card trace info
    public static class LastLocationInfo {
        private final String location;
        private final long timestamp;

        public LastLocationInfo(String location, long timestamp) {
            this.location = location;
            this.timestamp = timestamp;
        }

        public String getLocation() {
            return location;
        }

        public long getTimestamp() {
            return timestamp;
        }
    }
}
