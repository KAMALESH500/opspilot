package com.opspilot.service;

import com.opspilot.dto.CommonDtos.PageResponse;
import com.opspilot.dto.MiscDtos.NotificationDto;
import com.opspilot.entity.Notification;
import com.opspilot.entity.User;
import com.opspilot.enums.NotificationType;
import com.opspilot.enums.Role;
import com.opspilot.exception.NotFoundException;
import com.opspilot.mapper.EntityMapper;
import com.opspilot.repository.NotificationRepository;
import com.opspilot.repository.UserRepository;
import com.opspilot.security.CurrentUser;
import com.opspilot.util.TimeUtil;
import com.opspilot.websocket.RealtimePublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

/** Stores notifications per user and pushes them to the browser over WebSocket. */
@Service
public class NotificationService {
    private final NotificationRepository repo;
    private final UserRepository users;
    private final RealtimePublisher realtime;
    private final CurrentUser currentUser;
    private final EntityMapper mapper;

    public NotificationService(NotificationRepository repo, UserRepository users, RealtimePublisher realtime,
                               CurrentUser currentUser, EntityMapper mapper) {
        this.repo = repo;
        this.users = users;
        this.realtime = realtime;
        this.currentUser = currentUser;
        this.mapper = mapper;
    }

    @Transactional
    public void notifyUsers(Collection<User> recipients, String title, String message, NotificationType type, Long incidentId) {
        Map<Long, User> unique = new LinkedHashMap<>();                 // de-duplicate recipients
        for (User u : recipients) if (u != null && u.isActive()) unique.putIfAbsent(u.getId(), u);
        for (User u : unique.values()) {
            Notification n = new Notification();
            n.setUser(u);
            n.setTitle(TimeUtil.cut(title, 200));
            n.setMessage(TimeUtil.cut(message, 1000));
            n.setType(type);
            n.setIncidentId(incidentId);
            n = repo.save(n);

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("id", n.getId());
            payload.put("title", n.getTitle());
            payload.put("message", n.getMessage());
            payload.put("type", n.getType());
            payload.put("incidentId", n.getIncidentId());
            payload.put("createdAt", n.getCreatedAt());
            realtime.toUser(u.getUsername(), payload);
        }
    }

    @Transactional
    public void notifyAdmins(String title, String message, NotificationType type, Long incidentId) {
        notifyUsers(users.findByRoleAndActiveTrue(Role.ADMIN), title, message, type, incidentId);
    }

    @Transactional(readOnly = true)
    public PageResponse<NotificationDto> mine(int page, int size) {
        User me = currentUser.require();
        Page<Notification> p = repo.findByUser_IdOrderByCreatedAtDesc(me.getId(), PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100)));
        return PageResponse.of(p, p.getContent().stream().map(mapper::toDto).toList());
    }

    @Transactional(readOnly = true)
    public long unreadCount() {
        return repo.countByUser_IdAndSeenFalse(currentUser.require().getId());
    }

    @Transactional
    public void markRead(Long id) {
        User me = currentUser.require();
        Notification n = repo.findById(id).filter(x -> x.getUser() != null && x.getUser().getId().equals(me.getId()))
                .orElseThrow(() -> new NotFoundException("Notification not found"));
        n.setSeen(true);
        repo.save(n);
    }

    @Transactional
    public int markAllRead() {
        return repo.markAllRead(currentUser.require().getId());
    }
}
