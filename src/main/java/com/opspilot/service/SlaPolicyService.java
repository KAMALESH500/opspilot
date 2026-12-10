package com.opspilot.service;

import com.opspilot.dto.SlaDtos.SlaPolicyDto;
import com.opspilot.dto.SlaDtos.SlaPolicyRequest;
import com.opspilot.entity.SlaPolicy;
import com.opspilot.exception.BadRequestException;
import com.opspilot.exception.ConflictException;
import com.opspilot.exception.NotFoundException;
import com.opspilot.mapper.EntityMapper;
import com.opspilot.repository.SlaPolicyRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Configurable SLA targets. Changes apply to incidents created or re-prioritised afterwards. */
@Service
public class SlaPolicyService {
    private final SlaPolicyRepository repo;
    private final AuditService audit;
    private final EntityMapper mapper;

    public SlaPolicyService(SlaPolicyRepository repo, AuditService audit, EntityMapper mapper) {
        this.repo = repo;
        this.audit = audit;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public List<SlaPolicyDto> list() { return repo.findAllByOrderByPriorityAsc().stream().map(mapper::toDto).toList(); }

    @Transactional
    public SlaPolicyDto create(SlaPolicyRequest r) {
        if (repo.existsByPriority(r.priority())) throw new ConflictException("A policy for " + r.priority() + " already exists - edit it instead");
        SlaPolicy p = new SlaPolicy();
        apply(p, r);
        p = repo.save(p);
        audit.log("SLA_POLICY_CREATED", "SlaPolicy", p.getId(), p.getPriority() + " " + p.getResponseMinutes() + "/" + p.getResolutionMinutes() + " min");
        return mapper.toDto(p);
    }

    @Transactional
    public SlaPolicyDto update(Long id, SlaPolicyRequest r) {
        SlaPolicy p = repo.findById(id).orElseThrow(() -> new NotFoundException("SLA policy not found"));
        if (p.getPriority() != r.priority()) throw new BadRequestException("The priority of an existing policy cannot be changed");
        apply(p, r);
        p = repo.save(p);
        audit.log("SLA_POLICY_UPDATED", "SlaPolicy", p.getId(), p.getPriority() + " " + p.getResponseMinutes() + "/" + p.getResolutionMinutes() + " min");
        return mapper.toDto(p);
    }

    private void apply(SlaPolicy p, SlaPolicyRequest r) {
        if (r.resolutionMinutes() <= r.responseMinutes()) throw new BadRequestException("Resolution time must be greater than response time");
        p.setPriority(r.priority());
        p.setResponseMinutes(r.responseMinutes());
        p.setResolutionMinutes(r.resolutionMinutes());
        if (r.active() != null) p.setActive(r.active());
    }
}
