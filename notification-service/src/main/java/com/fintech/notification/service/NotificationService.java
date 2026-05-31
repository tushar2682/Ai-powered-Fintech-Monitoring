package com.fintech.notification.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fintech.shared.dto.FraudAlert;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

import java.text.SimpleDateFormat;
import java.util.Date;

@Service
public class NotificationService {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @KafkaListener(topics = "fraud-alerts", groupId = "notification-group")
    public void processAlert(String message) {
        try {
            FraudAlert alert = objectMapper.readValue(message, FraudAlert.class);
            
            // Format Timestamp
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
            String formattedDate = sdf.format(new Date(alert.getAlertTimestamp()));

            // Print Stunning Console Banner
            System.out.println("\n");
            System.out.println("========================================================================");
            System.out.println("                      CRITICAL SECURITY FRAUD ALERT                     ");
            System.out.println("========================================================================");
            System.out.printf(" Alert ID    : %s%n", alert.getAlertId());
            System.out.printf(" Time        : %s%n", formattedDate);
            System.out.printf(" Cardholder  : %s%n", alert.getTransaction().getCardHolderName());
            System.out.printf(" Card Number : %s%n", maskCardNumber(alert.getTransaction().getCardNumber()));
            System.out.printf(" Amount      : $%,.2f (%s)%n", alert.getTransaction().getAmount(), alert.getTransaction().getCurrency());
            System.out.printf(" Location    : %s%n", alert.getTransaction().getLocation());
            System.out.printf(" Rules Hit   : %s%n", String.join(", ", alert.getFlaggedRules()));
            System.out.printf(" Risk Score  : %.2f%n", alert.getAiRiskScore());
            System.out.println("------------------------------------------------------------------------");
            System.out.println(" SIMULATED DISPATCH ACTIONS:");
            System.out.printf("   [SMS]   \"Aegis Alert: Card used for $%,.2f in %s. Repy YES to verify.\" -> SENT%n", 
                              alert.getTransaction().getAmount(), alert.getTransaction().getLocation());
            System.out.println("   [EMAIL] Critical Fraud notice dispatched to cardholder inbox -> DISPATCHED");
            System.out.println("   [APNS]  Push notification sent to client wallet -> RECEIVED");
            System.out.printf("   [CORE]  Triggering protocol: \"%s\" -> SUCCESS%n", alert.getRecommendedAction());
            System.out.println("========================================================================");
            System.out.println("\n");

        } catch (Exception e) {
            System.err.println("Error processing alert in Notification Service: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private String maskCardNumber(String cardNumber) {
        if (cardNumber == null || cardNumber.length() < 12) {
            return "****-****-****-****";
        }
        return cardNumber.substring(0, 4) + "-****-****-" + cardNumber.substring(cardNumber.length() - 4);
    }
}
