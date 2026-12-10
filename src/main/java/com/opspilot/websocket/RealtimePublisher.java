package com.opspilot.websocket;

import com.opspilot.entity.Incident;
import com.opspilot.util.JsonUtil;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Pushes events to browsers. Payloads are JSON strings. When called inside a database transaction the
 * message is sent only after the commit, so clients never refetch data that is not visible yet.
 */
@Component
public class RealtimePublisher {
    private final SimpMessagingTemplate template;

    public RealtimePublisher(SimpMessagingTemplate template) { this.template = template; }

    public void incidentEvent(String type, Incident incident) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", type);
        m.put("incidentId", incident.getId());
        m.put("refNo", incident.getRefNo());
        m.put("title", incident.getTitle());
        m.put("priority", incident.getPriority());
        m.put("status", incident.getStatus());
        String json = JsonUtil.toJson(m);
        afterCommit(() -> {
            template.convertAndSend("/topic/incidents", json);
            template.convertAndSend("/topic/dashboard", "{\"type\":\"refresh\"}");
        });
    }

    public void dashboardRefresh() {
        afterCommit(() -> template.convertAndSend("/topic/dashboard", "{\"type\":\"refresh\"}"));
    }

    public void toUser(String username, Map<String, Object> payload) {
        String json = JsonUtil.toJson(payload);
        afterCommit(() -> template.convertAndSendToUser(username, "/queue/notifications", json));
    }

    private void afterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() { action.run(); }
            });
        } else {
            action.run();
        }
    }
}
