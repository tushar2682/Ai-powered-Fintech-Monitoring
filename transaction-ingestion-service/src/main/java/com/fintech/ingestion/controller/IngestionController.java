package com.fintech.ingestion.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fintech.shared.dto.Transaction;
import com.fintech.shared.dto.TransactionStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/transactions")
@CrossOrigin(origins = "*")
public class IngestionController {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private static final String TOPIC = "transactions-raw";

    @Autowired
    public IngestionController(KafkaTemplate<String, String> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = new ObjectMapper();
    }

    @PostMapping
    public ResponseEntity<?> ingestTransaction(@RequestBody Transaction request) {
        try {
            // Validation Checks
            if (request.getCardNumber() == null || !request.getCardNumber().matches("\\d{13,19}")) {
                return ResponseEntity.badRequest().body("Invalid Card Number. Must be a numeric string of length 13-19.");
            }
            if (request.getAmount() <= 0) {
                return ResponseEntity.badRequest().body("Transaction amount must be strictly positive.");
            }
            if (request.getCardHolderName() == null || request.getCardHolderName().trim().isEmpty()) {
                return ResponseEntity.badRequest().body("Cardholder Name is required.");
            }
            if (request.getLocation() == null || request.getLocation().trim().isEmpty()) {
                return ResponseEntity.badRequest().body("Location is required.");
            }
            if (request.getMerchant() == null || request.getMerchant().trim().isEmpty()) {
                return ResponseEntity.badRequest().body("Merchant is required.");
            }

            // Enrich transaction DTO
            request.setTransactionId(UUID.randomUUID().toString());
            request.setTimestamp(System.currentTimeMillis());
            request.setStatus(TransactionStatus.PENDING);
            request.setFraudScore(0.0);
            request.setFailureReason(null);

            // Serialize and publish to Kafka
            String message = objectMapper.writeValueAsString(request);
            System.out.println("Ingestion Service Publishing to topic " + TOPIC + ": " + request.getTransactionId());
            kafkaTemplate.send(TOPIC, request.getTransactionId(), message);

            return ResponseEntity.ok(request);

        } catch (Exception e) {
            System.err.println("Error in Ingestion Controller: " + e.getMessage());
            e.printStackTrace();
            return ResponseEntity.internalServerError().body("An internal error occurred: " + e.getMessage());
        }
    }
}
