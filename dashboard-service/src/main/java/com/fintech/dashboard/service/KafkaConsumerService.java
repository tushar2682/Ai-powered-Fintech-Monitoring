package com.fintech.dashboard.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fintech.dashboard.entity.FraudAlertEntity;
import com.fintech.dashboard.entity.TransactionEntity;
import com.fintech.dashboard.repository.FraudAlertRepository;
import com.fintech.dashboard.repository.TransactionRepository;
import com.fintech.shared.dto.FraudAlert;
import com.fintech.shared.dto.Transaction;
import com.fintech.shared.dto.TransactionStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

@Service
public class KafkaConsumerService {

    private final TransactionRepository transactionRepository;
    private final FraudAlertRepository fraudAlertRepository;
    private final SimpMessagingTemplate messagingTemplate;
    private final ObjectMapper objectMapper;

    @Autowired
    public KafkaConsumerService(TransactionRepository transactionRepository,
                                FraudAlertRepository fraudAlertRepository,
                                SimpMessagingTemplate messagingTemplate) {
        this.transactionRepository = transactionRepository;
        this.fraudAlertRepository = fraudAlertRepository;
        this.messagingTemplate = messagingTemplate;
        this.objectMapper = new ObjectMapper();
    }

    @KafkaListener(topics = "transactions-monitored", groupId = "dashboard-group")
    public void consumeTransaction(String message) {
        try {
            Transaction transaction = objectMapper.readValue(message, Transaction.class);
            System.out.println("Dashboard Service Consumed Transaction: " + transaction.getTransactionId() + " [" + transaction.getStatus() + "]");

            // Save to DB
            TransactionEntity entity = new TransactionEntity();
            entity.setTransactionId(transaction.getTransactionId());
            entity.setCardNumber(maskCardNumber(transaction.getCardNumber()));
            entity.setCardHolderName(transaction.getCardHolderName());
            entity.setAmount(transaction.getAmount());
            entity.setCurrency(transaction.getCurrency());
            entity.setMerchant(transaction.getMerchant());
            entity.setLocation(transaction.getLocation());
            entity.setTimestamp(transaction.getTimestamp());
            entity.setStatus(transaction.getStatus());
            entity.setFraudScore(transaction.getFraudScore());
            entity.setFailureReason(transaction.getFailureReason());
            transactionRepository.save(entity);

            // Push transaction via WebSocket
            messagingTemplate.convertAndSend("/topic/transactions", entity);

            // Push updated metrics
            sendMetrics();

        } catch (Exception e) {
            System.err.println("Error processing transaction in dashboard consumer: " + e.getMessage());
            e.printStackTrace();
        }
    }

    @KafkaListener(topics = "fraud-alerts", groupId = "dashboard-group")
    public void consumeAlert(String message) {
        try {
            FraudAlert alert = objectMapper.readValue(message, FraudAlert.class);
            System.out.println("Dashboard Service Consumed Fraud Alert: " + alert.getAlertId() + " Risk: " + alert.getAiRiskScore());

            // Save to DB
            FraudAlertEntity entity = new FraudAlertEntity();
            entity.setAlertId(alert.getAlertId());
            entity.setTransactionId(alert.getTransaction().getTransactionId());
            entity.setCardNumber(maskCardNumber(alert.getTransaction().getCardNumber()));
            entity.setCardHolderName(alert.getTransaction().getCardHolderName());
            entity.setAmount(alert.getTransaction().getAmount());
            entity.setLocation(alert.getTransaction().getLocation());
            entity.setFlaggedRules(String.join(", ", alert.getFlaggedRules()));
            entity.setAiRiskScore(alert.getAiRiskScore());
            entity.setAlertTimestamp(alert.getAlertTimestamp());
            entity.setRecommendedAction(alert.getRecommendedAction());
            fraudAlertRepository.save(entity);

            // Push alert via WebSocket
            messagingTemplate.convertAndSend("/topic/alerts", entity);

            // Push updated metrics
            sendMetrics();

        } catch (Exception e) {
            System.err.println("Error processing fraud alert in dashboard consumer: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void sendMetrics() {
        try {
            long totalCount = transactionRepository.count();
            long fraudCount = fraudAlertRepository.count();
            
            double fraudRate = totalCount == 0 ? 0.0 : ((double) fraudCount / totalCount) * 100.0;
            
            // Sum of transaction amounts
            double totalVolume = transactionRepository.findAll().stream()
                    .mapToDouble(TransactionEntity::getAmount)
                    .sum();

            Map<String, Object> metrics = new HashMap<>();
            metrics.put("totalTransactions", totalCount);
            metrics.put("fraudTransactions", fraudCount);
            metrics.put("fraudRate", Double.parseDouble(String.format("%.2f", fraudRate)));
            metrics.put("totalVolume", Double.parseDouble(String.format("%.2f", totalVolume)));
            
            messagingTemplate.convertAndSend("/topic/metrics", metrics);
        } catch (Exception e) {
            System.err.println("Error generating websocket metrics: " + e.getMessage());
        }
    }

    private String maskCardNumber(String cardNumber) {
        if (cardNumber == null || cardNumber.length() < 12) {
            return "****-****-****-****";
        }
        return cardNumber.substring(0, 4) + "-****-****-" + cardNumber.substring(cardNumber.length() - 4);
    }
}
