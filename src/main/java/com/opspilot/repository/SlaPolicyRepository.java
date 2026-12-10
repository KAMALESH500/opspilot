package com.opspilot.repository;

import com.opspilot.entity.SlaPolicy;
import com.opspilot.enums.Priority;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SlaPolicyRepository extends JpaRepository<SlaPolicy, Long> {
    Optional<SlaPolicy> findByPriorityAndActiveTrue(Priority priority);
    boolean existsByPriority(Priority priority);
    List<SlaPolicy> findAllByOrderByPriorityAsc();
}
