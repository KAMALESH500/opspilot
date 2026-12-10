package com.opspilot.service;

import com.opspilot.dto.CommonDtos.PageResponse;
import com.opspilot.dto.MiscDtos.AuditDto;
import com.opspilot.entity.AuditLog;
import com.opspilot.entity.User;
import com.opspilot.mapper.EntityMapper;
import com.opspilot.repository.AuditLogRepository;
import com.opspilot.security.CurrentUser;
import com.opspilot.util.TimeUtil;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Records who did what (Module 10) and serves the Audit Logs page. */
@Service
public class AuditService {
    private final AuditLogRepository repo;
    private final CurrentUser currentUser;
    private final EntityMapper mapper;

    public AuditService(AuditLogRepository repo, CurrentUser currentUser, EntityMapper mapper) {
        this.repo = repo;
        this.currentUser = currentUser;
        this.mapper = mapper;
    }

    /** Logs an action performed by the signed-in user (or "system" in scheduled work). */
    @Transactional
    public void log(String action, String entityType, Long entityId, String details) {
        logAs(currentUser.find().orElse(null), action, entityType, entityId, details);
    }

    /** Logs an action for an explicit actor (e.g. at login, before the security context exists). */
    @Transactional
    public void logAs(User actor, String action, String entityType, Long entityId, String details) {
        AuditLog a = new AuditLog();
        a.setActor(actor);
        a.setActorUsername(actor == null ? "system" : actor.getUsername());
        a.setAction(action);
        a.setEntityType(entityType);
        a.setEntityId(entityId);
        a.setDetails(TimeUtil.cut(details, 1000));
        a.setIp(clientIp());
        repo.save(a);
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditDto> search(String entityType, String action, String actor, LocalDate from, LocalDate to, int page, int size) {
        Specification<AuditLog> spec = (root, q, cb) -> {
            List<Predicate> p = new ArrayList<>();
            if (hasText(entityType)) p.add(cb.equal(root.get("entityType"), entityType.trim()));
            if (hasText(action)) p.add(cb.like(cb.lower(root.get("action")), "%" + action.trim().toLowerCase() + "%"));
            if (hasText(actor)) p.add(cb.like(cb.lower(root.get("actorUsername")), "%" + actor.trim().toLowerCase() + "%"));
            if (from != null) p.add(cb.greaterThanOrEqualTo(root.<Instant>get("createdAt"), TimeUtil.startOfDay(from)));
            if (to != null) p.add(cb.lessThan(root.<Instant>get("createdAt"), TimeUtil.endOfDayExclusive(to)));
            return cb.and(p.toArray(new Predicate[0]));
        };
        Page<AuditLog> result = repo.findAll(spec, PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100),
                Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id"))));
        return PageResponse.of(result, result.getContent().stream().map(mapper::toDto).toList());
    }

    private static boolean hasText(String s) { return s != null && !s.isBlank(); }

    private String clientIp() {
        return Optional.ofNullable(RequestContextHolder.getRequestAttributes())
                .filter(ServletRequestAttributes.class::isInstance)
                .map(a -> ((ServletRequestAttributes) a).getRequest().getRemoteAddr())
                .orElse(null);
    }
}
