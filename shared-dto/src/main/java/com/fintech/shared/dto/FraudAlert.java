package com.fintech.shared.dto;

import java.io.Serializable;
import java.util.List;

public class FraudAlert implements Serializable {
    private static final long serialVersionUID = 1L;

    private String alertId;
    private Transaction transaction;
    private List<String> flaggedRules;
    private double aiRiskScore;
    private long alertTimestamp;
    private String recommendedAction;

    public FraudAlert() {
    }

    public FraudAlert(String alertId, Transaction transaction, List<String> flaggedRules, 
                      double aiRiskScore, long alertTimestamp, String recommendedAction) {
        this.alertId = alertId;
        this.transaction = transaction;
        this.flaggedRules = flaggedRules;
        this.aiRiskScore = aiRiskScore;
        this.alertTimestamp = alertTimestamp;
        this.recommendedAction = recommendedAction;
    }

    // Getters and Setters
    public String getAlertId() {
        return alertId;
    }

    public void setAlertId(String alertId) {
        this.alertId = alertId;
    }

    public Transaction getTransaction() {
        return transaction;
    }

    public void setTransaction(Transaction transaction) {
        this.transaction = transaction;
    }

    public List<String> getFlaggedRules() {
        return flaggedRules;
    }

    public void setFlaggedRules(List<String> flaggedRules) {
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

    @Override
    public String toString() {
        return "FraudAlert{" +
                "alertId='" + alertId + '\'' +
                ", transaction=" + transaction +
                ", flaggedRules=" + flaggedRules +
                ", aiRiskScore=" + aiRiskScore +
                ", alertTimestamp=" + alertTimestamp +
                ", recommendedAction='" + recommendedAction + '\'' +
                '}';
    }
}
