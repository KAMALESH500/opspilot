package com.opspilot.repository;

import com.opspilot.entity.IncidentAlert;
import com.opspilot.enums.IncidentStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface IncidentAlertRepository extends JpaRepository<IncidentAlert, Long> {
    List<IncidentAlert> findByIncident_IdOrderByLinkedAtDesc(Long incidentId);
    Optional<IncidentAlert> findByAlert_Id(Long alertId);
    /** Number of alerts of a service that belong to still-open incidents ("active alerts"). */
    long countByAlert_Service_IdAndIncident_StatusNotIn(Long serviceId, Collection<IncidentStatus> statuses);
}
