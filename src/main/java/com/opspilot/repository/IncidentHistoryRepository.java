package com.opspilot.repository;

import com.opspilot.entity.IncidentHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface IncidentHistoryRepository extends JpaRepository<IncidentHistory, Long> {
    List<IncidentHistory> findByIncident_IdOrderByCreatedAtDesc(Long incidentId);
    List<IncidentHistory> findTop15ByOrderByCreatedAtDesc();
}
