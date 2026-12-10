package com.opspilot.service;

import com.opspilot.dto.RuleDtos.RuleDto;
import com.opspilot.dto.RuleDtos.RuleRequest;
import com.opspilot.entity.ClassificationRule;
import com.opspilot.exception.ConflictException;
import com.opspilot.exception.NotFoundException;
import com.opspilot.mapper.EntityMapper;
import com.opspilot.repository.ClassificationRuleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Admin-configurable classification rules consumed by PriorityClassificationEngine. */
@Service
public class ClassificationRuleService {
    private final ClassificationRuleRepository repo;
    private final AuditService audit;
    private final EntityMapper mapper;

    public ClassificationRuleService(ClassificationRuleRepository repo, AuditService audit, EntityMapper mapper) {
        this.repo = repo;
        this.audit = audit;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public List<RuleDto> list() { return repo.findAllByOrderByRuleOrderAsc().stream().map(mapper::toDto).toList(); }

    @Transactional
    public RuleDto create(RuleRequest r) {
        ClassificationRule rule = new ClassificationRule();
        apply(rule, r);
        rule = save(rule);
        audit.log("RULE_CREATED", "ClassificationRule", rule.getId(), rule.getName());
        return mapper.toDto(rule);
    }

    @Transactional
    public RuleDto update(Long id, RuleRequest r) {
        ClassificationRule rule = repo.findById(id).orElseThrow(() -> new NotFoundException("Rule not found"));
        apply(rule, r);
        rule = save(rule);
        audit.log("RULE_UPDATED", "ClassificationRule", rule.getId(), rule.getName());
        return mapper.toDto(rule);
    }

    @Transactional
    public void delete(Long id) {
        ClassificationRule rule = repo.findById(id).orElseThrow(() -> new NotFoundException("Rule not found"));
        repo.delete(rule);
        audit.log("RULE_DELETED", "ClassificationRule", id, rule.getName());
    }

    private ClassificationRule save(ClassificationRule rule) {
        try {
            return repo.saveAndFlush(rule);
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            throw new ConflictException("A rule with this name already exists");
        }
    }

    private void apply(ClassificationRule rule, RuleRequest r) {
        rule.setName(r.name().trim());
        rule.setMinSeverity(r.minSeverity());
        rule.setMinCriticality(r.minCriticality());
        rule.setCustomerImpactRequired(Boolean.TRUE.equals(r.customerImpactRequired()));
        rule.setMinAffectedServices(r.minAffectedServices() == null ? 1 : r.minAffectedServices());
        rule.setResultingPriority(r.resultingPriority());
        rule.setRuleOrder(r.ruleOrder() == null ? 100 : r.ruleOrder());
        if (r.active() != null) rule.setActive(r.active());
    }
}
