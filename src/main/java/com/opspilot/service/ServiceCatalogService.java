package com.opspilot.service;

import com.opspilot.dto.ServiceDtos.ServiceDto;
import com.opspilot.dto.ServiceDtos.ServiceRequest;
import com.opspilot.entity.Incident;
import com.opspilot.entity.MonitoredService;
import com.opspilot.exception.ConflictException;
import com.opspilot.exception.NotFoundException;
import com.opspilot.mapper.EntityMapper;
import com.opspilot.repository.IncidentAlertRepository;
import com.opspilot.repository.IncidentRepository;
import com.opspilot.repository.MonitoredServiceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/** Register and manage monitored IT services (Module 2). */
@Service
public class ServiceCatalogService {
    private final MonitoredServiceRepository services;
    private final IncidentAlertRepository links;
    private final IncidentRepository incidents;
    private final AuditService audit;
    private final EntityMapper mapper;

    public ServiceCatalogService(MonitoredServiceRepository services, IncidentAlertRepository links, IncidentRepository incidents,
                                 AuditService audit, EntityMapper mapper) {
        this.services = services;
        this.links = links;
        this.incidents = incidents;
        this.audit = audit;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public List<ServiceDto> list() { return services.findAllByOrderByNameAsc().stream().map(this::toDto).toList(); }

    @Transactional(readOnly = true)
    public ServiceDto get(Long id) { return toDto(find(id)); }

    @Transactional
    public ServiceDto create(ServiceRequest r) {
        if (services.existsByNameIgnoreCase(r.name().trim())) throw new ConflictException("A service with this name already exists");
        MonitoredService s = new MonitoredService();
        apply(s, r);
        s.setLastCheckAt(Instant.now());
        s = services.save(s);
        audit.log("SERVICE_CREATED", "Service", s.getId(), s.getName());
        return toDto(s);
    }

    @Transactional
    public ServiceDto update(Long id, ServiceRequest r) {
        MonitoredService s = find(id);
        if (services.existsByNameIgnoreCaseAndIdNot(r.name().trim(), id)) throw new ConflictException("A service with this name already exists");
        apply(s, r);
        s = services.save(s);
        audit.log("SERVICE_UPDATED", "Service", s.getId(), s.getName());
        return toDto(s);
    }

    private void apply(MonitoredService s, ServiceRequest r) {
        s.setName(r.name().trim());
        s.setDescription(r.description());
        s.setCategory(r.category());
        s.setCriticality(r.criticality());
        if (r.customerFacing() != null) s.setCustomerFacing(r.customerFacing());
        if (r.active() != null) s.setActive(r.active());
    }

    private ServiceDto toDto(MonitoredService s) {
        return mapper.toDto(s, links.countByAlert_Service_IdAndIncident_StatusNotIn(s.getId(), Incident.DONE_STATUSES),
                incidents.countByService_IdAndStatusNotIn(s.getId(), Incident.DONE_STATUSES));
    }

    private MonitoredService find(Long id) { return services.findById(id).orElseThrow(() -> new NotFoundException("Service not found")); }
}
