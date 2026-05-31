@echo off
title Aegis Fintech Transaction Monitoring Orchestrator
echo ====================================================================
echo             BUILDING MICROSERVICES PIPELINE (Please Wait)
echo ====================================================================
call mvnw clean package -DskipTests

if %ERRORLEVEL% neq 0 (
    echo.
    echo [CRITICAL ERROR] Maven compilation failed. Please check build errors.
    pause
    exit /b %ERRORLEVEL%
)

echo.
echo ====================================================================
echo             STARTING INFRASTRUCTURE AND CENTRAL HUB
echo ====================================================================
echo Starting Dashboard Service and Embedded Kafka Broker (Port 8080 and 9092)...
start "Aegis - Dashboard Service [Port 8080/9092]" cmd /k "mvnw spring-boot:run -pl dashboard-service"

echo Waiting 8 seconds for Kafka Broker and Central Hub to boot up...
timeout /t 8 /nobreak > nul

echo.
echo ====================================================================
echo             STARTING CORE MICROSERVICES PIPELINE
echo ====================================================================

echo Starting Transaction Ingestion Service (Port 8081)...
start "Aegis - Ingestion Service [Port 8081]" cmd /k "mvnw spring-boot:run -pl transaction-ingestion-service"

echo Starting Fraud Detection Engine (Port 8082)...
start "Aegis - Fraud Detection Service [Port 8082]" cmd /k "mvnw spring-boot:run -pl fraud-detection-service"

echo Starting Notification Dispatcher (Port 8083)...
start "Aegis - Notification Service [Port 8083]" cmd /k "mvnw spring-boot:run -pl notification-service"

echo.
echo ====================================================================
echo  System initialized successfully!
echo  Open your web browser at: http://localhost:8080
echo  Use the simulator to send events and view the live Kafka stream.
echo ====================================================================
pause
