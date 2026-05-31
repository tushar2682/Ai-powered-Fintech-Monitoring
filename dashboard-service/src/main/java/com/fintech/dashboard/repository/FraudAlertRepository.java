package com.fintech.dashboard.repository;

import com.fintech.dashboard.entity.FraudAlertEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface FraudAlertRepository extends JpaRepository<FraudAlertEntity, String> {
}
