# Aegis Fintech: Real-Time Transaction Monitoring System
## Interview & Project Knowledge Guide

Welcome to the comprehensive technical documentation and interview preparation guide for **Aegis Fintech**. This guide is designed to prepare you for any technical interviews, system design discussions, or code walkthroughs regarding this project.

---

## 1. System Architecture Overview

Aegis Fintech is an **event-driven, microservices-based transaction monitoring system** designed to ingest financial transactions, evaluate them in real-time for fraud, trigger security alerts, and visualize the live data flow.

### Event-Driven Pipeline Workflow

```mermaid
sequenceDiagram
    autonumber
    actor Client as Client / Simulator
    participant Ingest as Transaction Ingestion Service (8081)
    participant Kafka as Embedded Kafka Broker (9092)
    participant Fraud as Fraud Detection Service (8082)
    participant Notify as Notification Service (8083)
    participant Dash as Dashboard Service (8085)
    actor UI as Web UI (8080)

    Client->>Ingest: POST /api/transactions (JSON Payload)
    Note over Ingest: Validate card, amount, & details.<br/>Enrich with UUID & status (PENDING)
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
    Note over Notify: Format banner, simulate channels<br/>(SMS, Email, Push Notification, API Action)

    Note over Dash: Listening to both topics
    Kafka->>Dash: Consume Monitored Transactions & Alerts
    Note over Dash: Save to In-Memory H2 DB & compute metrics
    Dash-->>UI: WebSocket STOMP: Push Transactions, Alerts, Metrics
    UI-->>Client: View real-time system status
```

---

## 2. Microservices Architecture & Modules

The project is structured as a Maven multi-module application containing five key components:

### 1. `shared-dto` (Common Domain Model)
* **Role**: Shared library containing POJOs (Plain Old Java Objects) used across all microservices to enforce schema integrity.
* **Key Classes**:
  * [Transaction](file:///c:/Users/uniya/Desktop/projects/AI-Powered%20Fintech%20Transaction%20Monitoring%20System/shared-dto/src/main/java/com/fintech/shared/dto/Transaction.java): Holds transaction fields (`transactionId`, `cardNumber`, `amount`, `merchant`, `location`, `timestamp`, `status`, `fraudScore`, `failureReason`).
  * [FraudAlert](file:///c:/Users/uniya/Desktop/projects/AI-Powered%20Fintech%20Transaction%20Monitoring%20System/shared-dto/src/main/java/com/fintech/shared/dto/FraudAlert.java): Represents generated alerts, packaging the original transaction, triggered rules, AI risk score, and recommended automated actions.
  * [TransactionStatus](file:///c:/Users/uniya/Desktop/projects/AI-Powered%20Fintech%20Transaction%20Monitoring%20System/shared-dto/src/main/java/com/fintech/shared/dto/TransactionStatus.java): Enum with values `PENDING`, `APPROVED`, `FLAGGED`.

### 2. `transaction-ingestion-service` (Port 8081)
* **Role**: Gateway API serving as the entrypoint for raw transactions.
* **Key Endpoint**: `POST /api/transactions`
* **Workflow**:
  1. **Validation**: Enforces strict payload integrity constraints:
     * Card number must match regex pattern `\\d{13,19}`.
     * Transaction amount must be strictly positive (> 0.00).
     * Cardholder Name, Location, and Merchant must be non-empty strings.
  2. **Enrichment**: Dynamically assigns a unique UUID as the `transactionId`, appends a high-precision `timestamp`, sets the initial status to `PENDING`, and defaults the `fraudScore` to `0.0`.
  3. **Publishing**: Serializes the transaction payload using Jackson and publishes it to the `transactions-raw` Kafka topic.

### 3. `fraud-detection-service` (Port 8082)
* **Role**: High-throughput rule engine and AI modeling microservice.
* **Workflow**:
  1. **Consumer**: Consumes from the `transactions-raw` topic.
  2. **Stateful Rule Engine**:
     * **Velocity Rule (Rolling 10s Window)**: Evaluates the number of transactions per card. If a single card has more than 3 transactions in a rolling 10-second window, it triggers `VELOCITY_LIMIT_EXCEEDED` and overrides the risk score to at least `0.85`.
     * **Impossible Travel Rule (Rolling 5m Window)**: Stores the location and timestamp of the last swipe per card. If a transaction occurs from a different location within 5 minutes, it triggers `IMPOSSIBLE_TRAVEL` and overrides the risk score to at least `0.92`.
  3. **Mock AI Heuristics Engine**: Simulates predictive scoring using weighted variables:
     * Large transaction volumes (e.g., > $1000 adds `0.25`, > $5000 adds `0.65` to the score).
     * High-risk merchant tags (e.g., *crypto, casino, gold, luxury* adds `0.20`).
     * Tax-havens or high-risk locations (e.g., *Seychelles, Cayman Islands, Nigeria, Bahamas* adds `0.25`).
     * Simulates probability density jitter (+/- 5% random float) to mimic real model output.
  4. **Routing**:
     * If risk indicators trigger a rule or the AI score exceeds `0.70`, the transaction is updated to `FLAGGED` with failure reasons, sent to the `transactions-monitored` topic, and a `FraudAlert` is written to the `fraud-alerts` topic.
     * Otherwise, status is updated to `APPROVED` and written to `transactions-monitored`.

### 4. `notification-service` (Port 8083)
* **Role**: Simulated security dispatch center.
* **Workflow**:
  1. Consumes events from the `fraud-alerts` topic.
  2. Formats and prints a prominent terminal banner outlining the critical transaction details.
  3. Simulates downstream dispatch protocols: sending cardholder SMS warnings, email notifications, Apple Push Notification service (APNS) wallet notifications, and executing core system isolation requests (e.g., card freeze, OTP blocks).

### 5. `dashboard-service` (Port 8085 REST API / 8080 UI & 9092 Embedded Kafka)
* **Role**: UI server, historical data hub, and central event orchestrator.
* **Embedded Kafka**:
  * Upon booting, [DashboardApplication](file:///c:/Users/uniya/Desktop/projects/AI-Powered%20Fintech%20Transaction%20Monitoring%20System/dashboard-service/src/main/java/com/fintech/dashboard/DashboardApplication.java) launches an `EmbeddedKafkaZKBroker` listening on port `9092` with preconfigured topics. This removes the developer's dependency on running external Kafka instances or Docker compose containers locally.
* **Storage**: In-memory database (H2) mapped via Spring Data JPA. Exposes REST endpoints to query metrics, transactions, and alert histories.
* **WebSockets**: Implements STOMP over SockJS to broadcast incoming updates.
  * `/topic/transactions` (pushes monitored transaction logs).
  * `/topic/alerts` (pushes real-time security alerts).
  * `/topic/metrics` (pushes aggregated statistics: transaction volume, fraud rates).

---

## 3. Core Tech Stack and Concepts

| Technology / Pattern | Role in Aegis |
| :--- | :--- |
| **Spring Boot** | Core microservices framework providing DI, dependency injection, and autoconfiguration. |
| **Apache Kafka** | Distributed commit log acting as the async communication backbone between ingestion, fraud assessment, notification, and visualization. |
| **Spring WebSockets (STOMP / SockJS)** | Facilitates real-time, bi-directional, push-based communication from the server to the browser client dashboard. |
| **H2 Database** | Embedded database in the dashboard service to allow fast indexing and persistence of transactions and alerts. |
| **Spring Data JPA & Hibernate** | Object-Relational Mapping (ORM) used to persist and query H2 entities (`TransactionEntity` and `FraudAlertEntity`). |
| **ConcurrentHashMap** | High-performance, thread-safe in-memory maps in the fraud engine to hold state for velocity and travel heuristics. |

---

## 4. Key Architectural Patterns to Highlight

1. **Event-Driven Architecture (EDA)**
   * **Loose Coupling**: Ingestion knows nothing about how fraud detection runs. If the Fraud Detection service crashes, ingestion still accepts transactions—the events build up in Kafka and are processed when Fraud comes back online.
   * **Horizontal Scalability**: Each service can scale independently based on bottleneck requirements (e.g., if velocity rules become computationally expensive, scale up Fraud instances).
2. **Stateful Stream Processing**
   * Implementing sliding windows (`velocity` and `impossible travel`) requires keeping state. High-performance, concurrent maps keep track of the timestamps and geographic origins of recent swipes per credit card.
3. **PCI-DSS Compliance via Masking**
   * Primary Account Numbers (PANs / credit card numbers) are masked at the boundary of ingestion and consumption. In-memory databases and external logging systems only store masked strings (e.g., `4111-****-****-1111`) to prevent data leakage and comply with security standards.
4. **Local Infrastructure Decoupling**
   * By instantiating `EmbeddedKafkaZKBroker` inside the JVM runtime of the Dashboard service, developers can compile, run, and test the entire distributed event stream with a simple double-click script (`run-all.bat`).

---

## 5. Moving to Production: Scalability & Enterprise Architectures

If an interviewer asks **"How would you scale this architecture to handle millions of transactions per day in production?"**, prepare to address these modifications:

### A. Transitioning In-Memory State to Distributed Stores
* **Problem**: Currently, sliding window metrics (card location and swipe timestamps) are kept in-memory via Java maps (`ConcurrentHashMap`). If the `fraud-detection-service` restarts or runs in multiple instances, card swipe histories are lost or fragmented.
* **Production Solution**: Use a distributed key-value database like **Redis** (with TTL on keys corresponding to the sliding windows) or deploy **Kafka Streams / Apache Flink** using stateful K-Tables to run event-time window aggregations natively inside Kafka.

### B. Partitioning and Ordering Guarantees in Kafka
* **Problem**: To calculate velocity and impossible travel, swipes from the same credit card *must* be processed chronologically.
* **Production Solution**: Use `cardNumber` as the partition key when publishing to `transactions-raw`. Since Kafka guarantees that all events with the same key go to the same partition (and a single consumer thread handles a partition), we are guaranteed that events for a specific card are processed in order.

### C. Moving Beyond Embedded Brokers
* **Production Solution**: Replace `EmbeddedKafkaZKBroker` and `H2 Database` with dedicated enterprise clusters:
  * **Kafka**: Confluent Cloud or AWS MSK (Managed Streaming for Apache Kafka).
  * **Database**: High-write databases such as PostgreSQL with replication, Apache Cassandra, or Amazon DynamoDB for transaction historical storage.

### D. Upgrading the Machine Learning Service
* **Production Solution**: Replace the mock scoring method with a live Python service (FastAPI wrapping XGBoost/PyTorch models) deployed to AWS SageMaker or Kubernetes. Alternatively, run the model inside the Java process using the **ONNX Runtime Java API** to avoid network hop overheads and maintain sub-millisecond latencies.

---

## 6. Simulated Technical Interview Q&As

### Q1: Can you describe the overall flow of a transaction in your Aegis Fintech project?
**Answer:**
> "Aegis is an event-driven microservices pipeline. It starts when a transaction payload is sent via HTTP POST to the Ingestion Service. The Ingestion Service validates the request, generates a unique ID, tags it as `PENDING`, and publishes it to the `transactions-raw` Kafka topic.
>
> The Fraud Detection Service consumes from `transactions-raw`. It applies two stateful business rules—velocity and impossible travel—and runs a Mock AI scoring routine based on amount, merchant category, and risk location. If fraud indicators are found, the transaction status becomes `FLAGGED`, and a security warning is published to the `fraud-alerts` topic. Otherwise, it is marked `APPROVED`. The resulting status is published to the `transactions-monitored` topic.
>
> Downstream, the Notification Service consumes from `fraud-alerts` to simulate SMS/Email dispatch. Simultaneously, the Dashboard Service consumes from both `transactions-monitored` and `fraud-alerts`, persists the results in H2, and pushes updates to the frontend dashboard using WebSockets (STOMP)."

---

### Q2: Why did you choose Apache Kafka over a standard REST interface between your microservices?
**Answer:**
> "Kafka provides asynchronous decoupling, high-throughput capability, and message durability.
>
> If we used synchronous REST interfaces, the Ingestion Service would have to wait for the Fraud service, Notification service, and Database updates to complete before replying to the merchant client. Any slowdown downstream would block the ingestion gateway.
>
> With Kafka, the ingestion gateway replies to the client immediately after writing to the queue (sub-millisecond latency). If the fraud engine goes down or experiences traffic spikes, Kafka acts as a shock absorber, queuing the raw transactions safely without dropping messages or affecting client experience."

---

### Q3: How is the impossible travel rule implemented in your fraud detection engine?
**Answer:**
> "We keep a rolling cache of the last location and timestamp for each credit card using a ConcurrentHashMap. When a new transaction arrives:
> 1. We look up the card’s previous transaction.
> 2. If it exists, we check if the new location is different from the previous location.
> 3. If the location is different, we check the elapsed time. If the time difference is less than 5 minutes, we trigger the `IMPOSSIBLE_TRAVEL` rule.
>
> In production, we would extend this check using geospatial calculations (like the Haversine formula) to calculate the actual distance between the coordinates and check if the required travel velocity exceeds commercial aircraft speeds."

---

### Q4: In the Fraud Detection Service, how do you handle concurrency when tracking card state in-memory?
**Answer:**
> "We store the rolling swipe timestamps for a card in a `ConcurrentHashMap` where the value is a list of timestamps (`List<Long>`). Since multiple threads in the Spring Kafka consumer can process transactions simultaneously, we isolate operations on individual cards.
>
> We use a `synchronized` block locked on the specific card’s list instance. Inside the block, we remove entries older than 10 seconds, add the current timestamp, and verify if the list size exceeds our velocity limit of 3 swipes. This guarantees thread-safety and prevents race conditions on list mutation without locking the entire map."

---

### Q5: How does the dashboard receive instant updates without page refreshing?
**Answer:**
> "The dashboard is connected to the Dashboard Service via WebSockets, specifically utilizing the **SockJS client** and **STOMP protocol**.
>
> When the Dashboard Service's Kafka consumers process a transaction or alert, they call Spring's `SimpMessagingTemplate` to push the data directly onto specific WebSocket destination topics like `/topic/transactions` or `/topic/alerts`. The frontend client subscribes to these topics when the page loads, allowing it to dynamically append records and update metrics charts on-the-fly."

---

### Q6: If the Fraud Detection Service is scaled horizontally to run 5 instances, what happens to your in-memory state?
**Answer:**
> "Since the current implementation stores the velocity and location maps in local memory, scaling horizontally would break the logic. A card's first swipe might go to instance A, and the second swipe to instance B. Neither instance would have the complete history, causing us to miss fraud triggers.
>
> To resolve this in production, we would use:
> 1. **Kafka Partitioning**: We would configure the partition key of the `transactions-raw` topic to be the `cardNumber`. This ensures that all transactions for a specific card are always sent to the same partition, and therefore processed by the same instance of the consumer.
> 2. **Distributed Cache**: Alternatively, we would move the state out of JVM memory and into a distributed cache like Redis, where all service instances query a central, high-speed, key-value repository."

---

### Q7: Explain the mock AI heuristic logic in the fraud detection engine. How does it calculate risk?
**Answer:**
> "The mock AI engine uses a baseline risk score of `0.10` and layers on heuristics:
> * **Amount Surcharges**: Transactions between $1,000 and $5,000 add `0.25` to the score, and transactions over $5,000 add `0.65`.
> * **Merchant Category Analysis**: Lowercase string matching flags high-risk words like *crypto, coin, gold, casino, luxury, transfer*, adding `0.20`.
> * **Location-based Risk**: Flags transaction geographical origins in known tax-havens or high-risk jurisdictions (*Seychelles, Cayman, Nigeria, Bahamas*), adding `0.25`.
> * **Variance Jitter**: We add a minor random variance of +/- 5% to model the probabilistic uncertainty of actual machine learning neural networks.
>
> If the combined risk exceeds `0.70`, the AI flags the transaction as fraudulent."

---

### Q8: How did you implement Kafka for local development without making the user install a Kafka cluster?
**Answer:**
> "We utilized `EmbeddedKafkaZKBroker` from the `spring-kafka-test` library. Inside the `main` method of our Dashboard Service, we instantiate this embedded broker on port `9092` before launching the Spring context.
>
> We programmatically define our primary topics (`transactions-raw`, `transactions-monitored`, `fraud-alerts`) and configure listeners. When the other services launch, they connect directly to `localhost:9092` as if it were a full-scale cluster. This makes the local environment self-contained and simple to run."

---

### Q9: What happens if a Kafka consumer in the Dashboard service crashes? Do we lose transactions?
**Answer:**
> "No, we do not lose transactions because Kafka keeps track of consumer progress using **offsets**.
>
> Our consumer groups are configured with `spring.kafka.consumer.group-id=dashboard-group`. When the dashboard service crashes, the broker retains all messages. Once the dashboard service is restarted, it reconnects using the same group ID. Kafka reads the last committed offset and resumes streaming transactions from where it left off. Our configuration of `auto-offset-reset=earliest` also ensures that if a new consumer group is established, it starts processing from the beginning of the log."

---

### Q10: How does your system address data privacy and compliance like PCI-DSS?
**Answer:**
> "Storing raw 16-digit credit card numbers in databases or raw logs is a violation of PCI-DSS.
>
> In Aegis, we implement a card masking utility (`maskCardNumber`) at the boundary. Before saving any transaction to the dashboard H2 database or printing fraud notifications to the log stream, we mask the card number. The mask preserves only the first 4 and last 4 digits (e.g. `4111-****-****-1111`). This allows administrators and dashboard users to identify cards without exposing sensitive cardholder data."

---

### Q11: What is the purpose of the `/api/dashboard/reset` POST endpoint in your dashboard controller?
**Answer:**
> "The `/reset` endpoint is a utility built to support continuous testing and demonstrations.
>
> Calling it triggers Spring Data JPA to wipe all records in the transaction and fraud alert repositories. This allows developers to clear old logs and verify the dynamic charts and websocket updates from a clean state without needing to manually reconnect or reboot the H2 database."

---

### Q12: How are exceptions handled in your Kafka consumers?
**Answer:**
> "Each consumer listener is wrapped inside a robust `try-catch` block. If Jackson fails to deserialize a message, or if a database constraint occurs, the exception is caught, logged to the standard error stream, and the stack trace is printed.
>
> This prevents a single corrupt message from crashing the consumer container. In a production pipeline, we would configure a **Dead Letter Queue (DLQ)**. Instead of just logging the error, un-processable or corrupted payloads would be published to a `transactions-raw-dlt` (Dead Letter Topic) for offline inspection and manual reprocessing, allowing the main consumer thread to continue handling valid traffic."

---

### Q13: What is the advantage of using Maven multi-modules for this project?
**Answer:**
> "A Maven multi-module structure allows us to keep our microservices codebase clean, modular, and organized inside a single repository.
>
> By placing shared classes in a `shared-dto` module, we build it once, and the other services import it as a dependency. This ensures that any change to the `Transaction` schema propagates to ingestion, fraud, notifications, and dashboard simultaneously, preventing out-of-sync models while keeping each service's folder structure clean."

---

### Q14: How does Spring Boot map Java objects to the H2 database in this project?
**Answer:**
> "We use **Spring Data JPA** with **Hibernate** as the ORM engine.
>
> We created `TransactionEntity` and `FraudAlertEntity` annotated with `@Entity` to map to H2 database tables. We then extend `JpaRepository<Entity, Id>` to get out-of-the-box CRUD operations, sorted queries, and count aggregations. Our `application.properties` specifies `spring.jpa.hibernate.ddl-auto=update`, meaning Hibernate automatically inspects the entity definitions and creates or updates database tables upon service startup."

---

### Q15: How would you monitor the performance and health of these services in production?
**Answer:**
> "We would integrate **Spring Boot Actuator** in each microservice to expose standard health endpoints (`/actuator/health`, `/actuator/metrics`).
>
> These metrics would be collected by a monitoring agent like **Prometheus** and visualized in **Grafana** dashboards. We would track KPI metrics such as:
> * Transaction processing rate (throughput).
> * End-to-end latency (from ingestion to alert dispatch).
> * Kafka consumer lag (indicating if fraud detection is falling behind ingestion).
> * JVM garbage collection activity and CPU/memory utilization."

---

### Q16: Explain how you would prevent duplicate events (idempotence) in the ingestion and fraud services.
**Answer:**
> "In an event-driven system, network retries can lead to duplicate messages. We achieve idempotence through:
> 1. **Ingestion Service**: We configure the Kafka producer to use `enable.idempotence=true`, which guarantees that the broker discards duplicate writes caused by producer retries.
> 2. **Downstream Consumers (Fraud, Dashboard)**: We use the `transactionId` as a unique business key. Before writing a transaction to the database, we perform a check or rely on database-level unique constraints on `transaction_id`. If the ID already exists, we skip processing or update the existing record rather than inserting a duplicate."

---

### Q17: What are STOMP and SockJS, and why are they used instead of pure WebSockets?
**Answer:**
> "Pure WebSockets only provide a raw TCP connection for sending strings or binary data without a standardized routing protocol.
> * **SockJS**: Provides a fallback client. If a client's firewall or browser doesn't support WebSockets, SockJS automatically falls back to long-polling or HTTP streaming to preserve real-time updates.
> * **STOMP (Simple Text Oriented Messaging Protocol)**: Adds a sub-protocol layer over WebSockets. It defines structured frames (`CONNECT`, `SUBSCRIBE`, `SEND`) and destination paths (like `/topic/alerts`), allowing us to easily handle pub-sub routing similar to traditional message brokers."

---

### Q18: How does the system handle an impossible travel check if the customer has no previous transaction state?
**Answer:**
> "If a credit card has no previous swipe history recorded in `cardLocationMap`, the lookup returns `null`.
>
> The service skips the impossible travel comparison, updates the `cardLocationMap` with the new transaction's location and timestamp, and proceeds directly to the AI scoring routine. This ensures that first-time users or cards with expired state do not trigger false alarms."

---

### Q19: What is the significance of the `mvnw` and `mvnw.cmd` scripts?
**Answer:**
> "These represent the **Maven Wrapper**.
>
> They allow a developer to compile and package the project using the correct Maven version without needing Maven installed globally on their system. The wrapper automatically downloads the specified Maven binary on its first run, ensuring environment consistency and reducing onboarding friction."

---

### Q20: How would you test the Fraud Detection Service logic in isolation?
**Answer:**
> "We can write **JUnit integration tests** using `@SpringBootTest` and `@EmbeddedKafka`.
>
> We would inject a `KafkaTemplate` to publish mock payloads to `transactions-raw` and use a test consumer or `Mockito` to verify that the Fraud service consumes the event, applies the rules correctly, and writes the expected output to `transactions-monitored` and `fraud-alerts`. We can mock the timestamp offsets to verify that the velocity and travel limits trigger exactly when expected."
