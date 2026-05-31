package com.fintech.dashboard;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.kafka.test.EmbeddedKafkaZKBroker;

@SpringBootApplication
public class DashboardApplication {

    public static void main(String[] args) {
        // Start Embedded Kafka on port 9092 before Boot starts up
        try {
            System.out.println("=========================================================");
            System.out.println("STARTING EMBEDDED KAFKA BROKER ON PORT 9092...");
            System.out.println("=========================================================");
            
            EmbeddedKafkaZKBroker broker = new EmbeddedKafkaZKBroker(1, true, 1, 
                "transactions-raw", "transactions-monitored", "fraud-alerts");
            
            broker.kafkaPorts(9092);
            
            // Set properties to force listeners and avoid KRaft / local issues if any
            broker.brokerProperty("listeners", "PLAINTEXT://localhost:9092");
            broker.brokerProperty("port", "9092");
            
            broker.afterPropertiesSet();
            
            System.out.println("=========================================================");
            System.out.println("EMBEDDED KAFKA BROKER RUNNING AT: " + broker.getBrokersAsString());
            System.out.println("=========================================================");
        } catch (Exception e) {
            System.err.println("CRITICAL: Failed to start Embedded Kafka Broker: " + e.getMessage());
            e.printStackTrace();
        }

        SpringApplication.run(DashboardApplication.class, args);
    }
}
