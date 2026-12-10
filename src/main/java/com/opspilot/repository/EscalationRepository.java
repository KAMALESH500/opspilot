package com.opspilot.repository;

import com.opspilot.entity.Escalation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EscalationRepository extends JpaRepository<Escalation, Long> {
    List<Escalation> findByIncident_IdOrderByCreatedAtDesc(Long incidentId);
    Optional<Escalation> findFirstByIncident_IdOrderByCreatedAtDesc(Long incidentId);
}
