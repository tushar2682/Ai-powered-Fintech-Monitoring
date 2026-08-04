# Aegis Fintech: Interview Preparation Guide

This guide is designed to help you prepare for the behavioral, domain-specific, and system design portions of your interview. It teaches you how to present this project on your resume, how to pitch it in under 60 seconds, and explains key payment-industry standards.

---

## 1. How to Pitch the Project (60-Second Elevator Pitch)

When the interviewer asks: **"Can you tell me about a recent project you worked on?"**

> *"I recently built **Aegis Fintech**, a real-time event-driven transaction monitoring system designed to intercept and analyze credit card transactions to prevent fraud. The system is built as a microservices architecture using **Java 17, Spring Boot, and Apache Kafka**.*
> 
> *In this project, I designed an ingestion service that validates and enriches incoming transactions, streaming them into a Kafka pipeline. A stateful fraud-detection engine processes these streams in real-time, executing rolling-window rules like velocity limits and impossible travel anomalies, alongside a mock machine learning heuristic engine. Flagged anomalies immediately trigger notifications and update a live analytics dashboard via **WebSockets (STOMP/SockJS)**.*
>
> *I designed the system to decouple core services asynchronously, guaranteeing that high-volume payment processing remains non-blocking and highly fault-tolerant, while maintaining compliance with card security standards by masking sensitive data."*

---

## 2. Resume Bullet Points

Copy and adapt these bullets to showcase this project on your resume:

* **Designed and developed Aegis Fintech**, a real-time, event-driven payment monitoring microservice suite handling ingestion, stateful threat modeling, notifications, and analytics.
* **Implemented an asynchronous messaging pipeline** utilizing **Apache Kafka** to decouple transaction ingestion from downstream processing, ensuring high scalability and fault tolerance.
* **Engineered a stateful fraud rule engine** utilizing `ConcurrentHashMap` with thread-safe sliding time windows to detect high-frequency velocity attacks (swipes in 10s) and impossible travel geo-anomalies (location shifts under 5 min).
* **Built a real-time analytics dashboard** serving live status metrics, event charts, and security feeds to client frontends using **Spring WebSockets (STOMP protocol) and Chart.js**.
* **Enforced PCI-DSS card security compliance** by implementing data masking utilities at ingestion and persistence boundaries to protect cardholder primary account numbers (PAN).
* **Constructed a self-contained local orchestrator** using Java embedded Kafka brokers, eliminating external infrastructure dependencies and improving local testing speed.

---

## 3. Fintech Domain Knowledge Cheat Sheet

Interviewers in the financial sector will expect you to be familiar with these concepts:

| Term / Concept | What it means | How Aegis relates |
| :--- | :--- | :--- |
| **PCI-DSS Compliance** | Payment Card Industry Data Security Standard. A strict set of security requirements to ensure that all companies processing card information maintain a secure environment. | We mask card numbers (e.g., `4111-****-****-1111`) before writing them to the database or logging them to prevent cardholder data leaks. |
| **AML (Anti-Money Laundering)** | Laws and regulations designed to prevent criminals from disguising illegally obtained funds as legitimate income. | The stateful checks (velocity and geographical shifts) represent basic AML transaction monitoring safeguards. |
| **KYC (Know Your Customer)** | The process of verifying the identity of clients to prevent identity theft, financial fraud, and money laundering. | In our fraud system, transactions are analyzed against the customer's profile history (previous locations, transaction limits). |
| **Card-Not-Present (CNP) Fraud** | Fraudulent transactions where the physical card is not presented to the merchant (e.g., online shopping using stolen card details). | Our AI heuristics model assesses merchant categories (e.g., crypto, gold transfers) and transaction size, common indicators of CNP cash-out attempts. |
| **Velocity Attacks** | High-frequency attempts to drain funds or test stolen card numbers before they are blocked. | The `VELOCITY_LIMIT_EXCEEDED` rule checks if a card is swiped more than 3 times in a rolling 10-second window to block this attack. |
| **Impossible Travel Anomaly** | A card being swiped in two geographically distant locations within a timeframe that is physically impossible. | The `IMPOSSIBLE_TRAVEL` rule flags transactions that occur at different locations within 5 minutes. |

---

## 4. Behavioral Interview Prep (STAR Stories)

Practice explaining these scenarios during your interview:

### Scenario 1: Handling Concurrency and Thread Safety
* **Situation**: The fraud engine needed to keep track of a card's swipe history dynamically to check velocity rules.
* **Task**: Implement this in-memory list tracking without creating race conditions when a consumer is running on multiple threads.
* **Action**: I used a Java `ConcurrentHashMap` where each card mapped to a `List<Long>` representing swipe timestamps. Since lists in Java are not thread-safe, I wrapped timestamp operations in a `synchronized` block keyed to the specific card list instance. I pruned expired timestamps (>10 seconds) and checked the list size within this locked block.
* **Result**: This ensured that checking velocity was thread-safe per card, without locking the entire map and bottlenecking other credit cards.

### Scenario 2: Making Architectural Trade-Offs (Kafka vs. REST)
* **Situation**: We needed to connect the Ingestion, Fraud, and Notification services.
* **Task**: Decide whether to use synchronous REST API calls or asynchronous message queues.
* **Action**: I chose an event-driven architecture using Apache Kafka. In a REST model, if the Notification service is down or lagging, the Ingestion gateway blocks the checkout page. In my Kafka design, the Ingestion service posts a message to a topic and returns a success response instantly.
* **Result**: This isolated failures. If the Notification service goes down, Kafka queues the messages, and notifications catch up automatically when the service restarts without dropping transactions.

---

## 5. Day-by-Day 3-Day Preparation Plan

Follow this schedule to master this codebase before your interview:

### 📅 Day 1: Code Tracing & Execution
1. Run the system using `run-all.bat` and open the Web UI (`http://localhost:8080`).
2. Follow the lifecycle of a single transaction:
   * Trace the payload from [IngestionController](file:///c:/Users/uniya/Desktop/projects/AI-Powered%20Fintech%20Transaction%20Monitoring%20System/transaction-ingestion-service/src/main/java/com/fintech/ingestion/controller/IngestionController.java) to Kafka.
   * Trace the consumption and evaluations in [FraudDetectionService](file:///c:/Users/uniya/Desktop/projects/AI-Powered%20Fintech%20Transaction%20Monitoring%20System/fraud-detection-service/src/main/java/com/fintech/fraud/service/FraudDetectionService.java).
   * Trace how [NotificationService](file:///c:/Users/uniya/Desktop/projects/AI-Powered%20Fintech%20Transaction%20Monitoring%20System/notification-service/src/main/java/com/fintech/notification/service/NotificationService.java) prints details and simulates alerts.
   * Review how [KafkaConsumerService](file:///c:/Users/uniya/Desktop/projects/AI-Powered%20Fintech%20Transaction%20Monitoring%20System/dashboard-service/src/main/java/com/fintech/dashboard/service/KafkaConsumerService.java) saves data to H2 and updates the websocket.

### 📅 Day 2: System Design & Scaling Principles
1. Read Section 5 of [INTERVIEW_GUIDE.md](file:///c:/Users/uniya/Desktop/projects/AI-Powered%20Fintech%20Transaction%20Monitoring%20System/INTERVIEW_GUIDE.md) regarding production scaling.
2. Be ready to explain:
   * Why local in-memory maps fail if the fraud engine scales horizontally, and how **Redis** or **Kafka Streams** resolves this.
   * How choosing `cardNumber` as a Kafka partition key guarantees message ordering.
   * How a Dead Letter Queue (DLQ) handles parsing and serialization errors without blocking the stream.

### 📅 Day 3: Practicing Questions & Pitching
1. Practice the **Elevator Pitch** aloud until it flows naturally in under a minute.
2. Review the **Top 20 Q&As** in [INTERVIEW_GUIDE.md](file:///c:/Users/uniya/Desktop/projects/AI-Powered%20Fintech%20Transaction%20Monitoring%20System/INTERVIEW_GUIDE.md). Focus on the concurrency lock questions and Kafka offset recoveries.
3. Review the **STAR stories** in this guide to structure your behavioral answers.
