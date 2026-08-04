# Aegis Fintech: Real-Time Transaction Monitoring System

[![Java 17](https://img.shields.io/badge/Java-17-orange?logo=java&logoColor=white)](https://www.oracle.com/java/)
[![Spring Boot 3](https://img.shields.io/badge/Spring%20Boot-3.x-brightgreen?logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![Apache Kafka](https://img.shields.io/badge/Apache%20Kafka-Distributed-black?logo=apachekafka&logoColor=white)](https://kafka.apache.org/)
[![WebSockets](https://img.shields.io/badge/WebSockets-STOMP-blue)](https://spring.io/guides/gs/messaging-stomp-websocket/)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](https://opensource.org/licenses/MIT)

**Aegis Fintech** is a production-simulated, event-driven credit card transaction monitoring and fraud detection system. Built on a decentralized microservices architecture using **Spring Boot**, **Apache Kafka**, and **WebSockets**, it ingests high-throughput credit card transactions, evaluates them for fraudulent patterns in real-time, alerts downstream processors, and streams updates instantly to an analytics control panel.

Designed with **local developer zero-config** principles, it launches an embedded Kafka broker automatically on startup, eliminating external Docker or infrastructure setup dependencies.

---

## 🏗️ System Architecture

Aegis Fintech decouples transaction ingestion, real-time threat modeling, security dispatch, and client visualization into isolated asynchronous processes.

```mermaid
sequenceDiagram
    autonumber
    actor Client as Client / Simulator
    participant Ingest as Transaction Ingestion Service (8081)
    participant Kafka as Embedded Kafka Broker (9092)
    participant Fraud as Fraud Detection Service (8082)
    participant Notify as Notification Service (8083)
    participant Dash as Dashboard Service (8085)
    actor UI as Web UI (8085 Dashboard)

    Client->>Ingest: POST /api/transactions (JSON Payload)
    Note over Ingest: Validate card regex, amount > 0, details.<br/>Enrich with UUID & status (PENDING)
    Ingest->>Kafka: Publish to "transactions-raw"
    
    Note over Fraud: Listening to "transactions-raw"
    Kafka->>Fraud: Consume Raw Transaction
    Note over Fraud: Apply State-based Checks:<br/>1. Velocity Limit<br/>2. Impossible Travel<br/>3. Mock AI Model Heuristics
    
    alt Transaction is Legitimate
        Note over Fraud: Update status to APPROVED
        Fraud->>Kafka: Publish to "transactions-monitored"
    else Transaction is Fraudulent
        Note over Fraud: Update status to FLAGGED
        Fraud->>Kafka: Publish to "transactions-monitored"
        Fraud->>Kafka: Publish to "fraud-alerts" (with action guidelines)
    end

    Note over Notify: Listening to "fraud-alerts"
    Kafka->>Notify: Consume Fraud Alert
    Note over Notify: Format terminal banner, simulate SMS, Email, Push Notification, API freeze
    
    Note over Dash: Listening to both topics
    Kafka->>Dash: Consume Monitored Transactions & Alerts
    Note over Dash: Save to In-Memory H2 DB & compute metrics
    Dash-->>UI: WebSocket STOMP: Push Transactions, Alerts, Metrics
    UI-->>Client: View real-time system status
```

---

## 🛠️ Microservices Directory & Port Map

The codebase is organized as a Maven multi-module project:

| Module / Directory | Port | Key Technologies | Core Responsibility |
| :--- | :--- | :--- | :--- |
| 📦 **[shared-dto](file:///c:/Users/uniya/Desktop/projects/AI-Powered%20Fintech%20Transaction%20Monitoring%20System/shared-dto)** | — | Java 17, Lombok, Jackson | Centralized schemas (`Transaction`, `FraudAlert`, `TransactionStatus`) ensuring type safety across the distributed pipeline. |
| 🛡️ **[transaction-ingestion-service](file:///c:/Users/uniya/Desktop/projects/AI-Powered%20Fintech%20Transaction%20Monitoring%20System/transaction-ingestion-service)** | `8081` | Spring Boot, Spring Kafka | Public REST gateway validating, enriching, and partitioning raw financial transactions into the Kafka ingestion topic. |
| 🔍 **[fraud-detection-service](file:///c:/Users/uniya/Desktop/projects/AI-Powered%20Fintech%20Transaction%20Monitoring%20System/fraud-detection-service)** | `8082` | Spring Boot, Spring Kafka | High-speed stateful rules and scoring engine evaluating swipes for velocity limit, travel anomalies, and ML risk scores. |
| 🔔 **[notification-service](file:///c:/Users/uniya/Desktop/projects/AI-Powered%20Fintech%20Transaction%20Monitoring%20System/notification-service)** | `8083` | Spring Boot, Spring Kafka | Dispatch consumer simulating omnichannel client alerts (SMS, Email, Apple Push) and card isolation on critical fraud events. |
| 📊 **[dashboard-service](file:///c:/Users/uniya/Desktop/projects/AI-Powered%20Fintech%20Transaction%20Monitoring%20System/dashboard-service)** | `8085` | WebSockets (STOMP), H2 DB, Spring Data JPA | Embeds the Zookeeper-Kafka server on port `9092`. Persists transaction logs in H2 and pushes real-time metrics to the web UI. |

---

## 🔬 Stateful Fraud Detection Rules

Downstream transaction scoring relies on a mixture of stateful temporal rules and simulated predictive modeling:

1. **Velocity Rules (Rolling 10s Window)**: Evaluates high-frequency cards. If a single card number registers more than **3 swipes in a rolling 10-second window**, it triggers `VELOCITY_LIMIT_EXCEEDED` and flags the transaction immediately with a fraud score of **0.85+**.
2. **Impossible Travel Anomaly (Rolling 5m Window)**: Checks physical feasibility. If a transaction location differs from the card's previous location within **5 minutes**, it triggers `IMPOSSIBLE_TRAVEL` (fraud score **0.92+**).
3. **Mock AI Heuristics Engine**: Simulates predictive scoring using weighted features:
   - **Transaction Size**: Additive scaling weights (e.g., >$1,000 adds `0.25`, >$5,000 adds `0.65`).
   - **Merchant Flags**: High-risk categories like *Crypto, Casino, Gold, or Luxury Goods* add `0.20`.
   - **Geographic Origins**: Known tax havens or high-risk transaction regions add `0.25`.
   - **Model Jitter**: Adds a localized random variance (+/- 5%) to simulate production probability calculations.

---

## 🔒 PCI-DSS & Data Compliance

To align with the **Payment Card Industry Data Security Standard (PCI-DSS)**:
* Sensitive **Primary Account Numbers (PANs)** are masked at ingestion entry points and consumption edges.
* Database entries, network loggers, and console outputs only expose masked strings (e.g., `4111-****-****-1111`).
* Unmasked PANs are only parsed temporarily in memory for hashing and partitioning keys, maintaining strict boundary safety.

---

## 📈 Enterprise Production Scaling Roadmap

To transition this local development architecture to handle millions of transactions per day in a cloud environment, the following design changes are recommended:

* **Distributed State Management**: Replace in-memory state tracking (`ConcurrentHashMap` in the fraud service) with a distributed, high-speed cache like **Redis** (with TTL constraints matching the sliding windows) or deploy **Kafka Streams / Apache Flink** using stateful K-Tables to run event-time window aggregations natively.
* **Chronological Ordering Guarantees**: Use the credit card's `cardNumber` as the **Kafka Partition Key** when publishing to the raw stream. This guarantees that all transactions for a specific credit card are mapped to the same partition and consumed sequentially by the same consumer instance, preventing race conditions on velocity checks.
* **Fault Isolation (DLQ)**: Configure a **Dead Letter Queue (DLQ)** topic to capture malformed or unparseable JSON payloads, ensuring stream processing is never blocked by dirty datasets.

---

## ⚡ How to Run Locally

### Prerequisites
* **Java 17 SDK** or higher installed.
* **Maven 3.6+** installed (or use the included `./mvnw` wrapper).

### One-Click Startup (Windows)
Double-click or execute the bootstrapper in your terminal:
```cmd
run-all.bat
```
*This compiles the multi-module project and starts the 5 microservices in separate command prompt consoles.*

### Manual Startup (Cross-Platform)
If you prefer running services manually, start them in the following order:
1. **Dashboard & Kafka Broker**:
   ```bash
   ./mvnw spring-boot:run -pl dashboard-service
   ```
2. *(Wait 8 seconds for Kafka to initialize on port 9092)*
3. **Transaction Ingestion**:
   ```bash
   ./mvnw spring-boot:run -pl transaction-ingestion-service
   ```
4. **Fraud Detection Engine**:
   ```bash
   ./mvnw spring-boot:run -pl fraud-detection-service
   ```
5. **Notification Service**:
   ```bash
   ./mvnw spring-boot:run -pl notification-service
   ```

### Accessing the System
* **Web UI Dashboard**: **`http://localhost:8085`**
* **In-Memory H2 DB Console**: `http://localhost:8085/h2-console`
  - *JDBC URL*: `jdbc:h2:mem:dashboarddb`
  - *Username*: `sa` | *Password*: *(blank)*

---

## 🎮 Testing the Pipeline

1. Open the UI at **`http://localhost:8085`**.
2. Locate the **Transaction Simulator** console on the right side of the page.
3. Click the **"Auto-fill Demo Details"** button to load a realistic transaction payload, or select one of the built-in scenarios (e.g., *Velocity Attack* or *Impossible Travel*).
4. Click **"Inject Transaction"** (or **"Quick Inject"**) to stream the transaction into the ingestion endpoint.
5. Watch the transaction logs, alert feeds, and volume graphs update instantly in real-time as the events flow through Kafka!

---

## 📖 Study & Interview Resources

If you are preparing for a technical review or an interview using this project, refer to the included guides:
* 🎓 **[INTERVIEW_GUIDE.md](file:///c:/Users/uniya/Desktop/projects/AI-Powered%20Fintech%20Transaction%20Monitoring%20System/INTERVIEW_GUIDE.md)**: Deep architectural insights, production scaling guides, and **20 detailed technical Q&As** on the codebase.
* 📋 **[PREPARATION_GUIDE.md](file:///c:/Users/uniya/Desktop/projects/AI-Powered%20Fintech%20Transaction%20Monitoring%20System/PREPARATION_GUIDE.md)**: 60-second elevator pitches, ready-to-use resume bullet points, credit card fraud domain sheets (PCI-DSS, AML, CNP), STAR method behavioral stories, and a 3-day study plan.
