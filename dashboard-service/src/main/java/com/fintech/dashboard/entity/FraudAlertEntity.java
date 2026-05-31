package com.fintech.dashboard.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "fraud_alerts")
public class FraudAlertEntity {

    @Id
    private String alertId;
    private String transactionId;
    private String cardNumber;
    private String cardHolderName;
    private double amount;
    private String location;
    private String flaggedRules; // Comma separated rules
    private double aiRiskScore;
    private long alertTimestamp;
    private String recommendedAction;

    public FraudAlertEntity() {
    }

    public String getAlertId() {
        return alertId;
    }

    public void setAlertId(String alertId) {
        this.alertId = alertId;
    }

    public String getTransactionId() {
        return transactionId;
    }

    public void setTransactionId(String transactionId) {
        this.transactionId = transactionId;
    }

    public String getCardNumber() {
        return cardNumber;
    }

    public void setCardNumber(String cardNumber) {
        this.cardNumber = cardNumber;
    }

    public String getCardHolderName() {
        return cardHolderName;
    }

    public void setCardHolderName(String cardHolderName) {
        this.cardHolderName = cardHolderName;
    }

    public double getAmount() {
        return amount;
    }

    public void setAmount(double amount) {
        this.amount = amount;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public String getFlaggedRules() {
        return flaggedRules;
    }

    public void setFlaggedRules(String flaggedRules) {
        this.flaggedRules = flaggedRules;
    }

    public double getAiRiskScore() {
        return aiRiskScore;
    }

    public void setAiRiskScore(double aiRiskScore) {
        this.aiRiskScore = aiRiskScore;
    }

    public long getAlertTimestamp() {
        return alertTimestamp;
    }

    public void setAlertTimestamp(long alertTimestamp) {
        this.alertTimestamp = alertTimestamp;
    }

    public String getRecommendedAction() {
        return recommendedAction;
    }

    public void setRecommendedAction(String recommendedAction) {
        this.recommendedAction = recommendedAction;
    }
}
