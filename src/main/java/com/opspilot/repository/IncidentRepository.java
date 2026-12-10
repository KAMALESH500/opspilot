package com.opspilot.repository;

import com.opspilot.entity.Incident;
import com.opspilot.enums.AlertCategory;
import com.opspilot.enums.IncidentStatus;
import com.opspilot.enums.Priority;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface IncidentRepository extends JpaRepository<Incident, Long>, JpaSpecificationExecutor<Incident> {

    /** Duplicate detection: the newest still-open incident with this fingerprint that received an alert recently. */
    Optional<Incident> findFirstByFingerprintAndStatusNotInAndLastAlertAtGreaterThanEqualOrderByLastAlertAtDesc(
            String fingerprint, Collection<IncidentStatus> statuses, Instant since);

    List<Incident> findByStatusNotIn(Collection<IncidentStatus> statuses);
    List<Incident> findByAssignedEngineer_IdAndStatusNotIn(Long engineerId, Collection<IncidentStatus> statuses);
    List<Incident> findByService_IdAndStatusNotIn(Long serviceId, Collection<IncidentStatus> statuses);
    List<Incident> findByCreatedAtGreaterThanEqual(Instant since);
    List<Incident> findByResolvedAtGreaterThanEqual(Instant since);

    long countByStatusNotIn(Collection<IncidentStatus> statuses);
    long countByStatus(IncidentStatus status);
    long countByPriorityAndStatusNotIn(Priority priority, Collection<IncidentStatus> statuses);
    long countByAssignedTeam_IdAndStatusNotIn(Long teamId, Collection<IncidentStatus> statuses);
    long countByAssignedEngineer_IdAndStatusNotIn(Long engineerId, Collection<IncidentStatus> statuses);
    long countByService_IdAndStatusNotIn(Long serviceId, Collection<IncidentStatus> statuses);
    long countByResponseBreachedTrueOrResolutionBreachedTrue();

    /** Distinct OTHER services that currently have an open incident in this category with recent alerts. */
    @Query("select count(distinct i.service.id) from Incident i "
            + "where i.category = :category and i.status not in :done and i.lastAlertAt >= :since "
            + "and i.service.id <> :excludeServiceId")
    long countOtherAffectedServices(@Param("category") AlertCategory category,
                                    @Param("done") Collection<IncidentStatus> done,
                                    @Param("since") Instant since,
                                    @Param("excludeServiceId") Long excludeServiceId);

    @Query("select i.priority, count(i) from Incident i group by i.priority")
    List<Object[]> countGroupedByPriority();

    @Query("select i.status, count(i) from Incident i group by i.status")
    List<Object[]> countGroupedByStatus();

    @Query("select i.category, count(i) from Incident i group by i.category")
    List<Object[]> countGroupedByCategory();

    @Query(value = "select nextval('incident_ref_seq')", nativeQuery = true)
    Long nextRefNumber();
}
