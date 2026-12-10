package com.opspilot.controller;

import com.opspilot.dto.CommonDtos.PageResponse;
import com.opspilot.dto.MiscDtos.NotificationDto;
import com.opspilot.service.NotificationService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** The signed-in user's own notifications. */
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {
    private final NotificationService notifications;

    public NotificationController(NotificationService notifications) { this.notifications = notifications; }

    @GetMapping
    public PageResponse<NotificationDto> list(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "15") int size) {
        return notifications.mine(page, size);
    }

    @GetMapping("/unread-count")
    public Map<String, Long> unreadCount() { return Map.of("count", notifications.unreadCount()); }

    @PatchMapping("/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markRead(@PathVariable Long id) { notifications.markRead(id); }

    @PatchMapping("/read-all")
    public Map<String, Integer> markAllRead() { return Map.of("updated", notifications.markAllRead()); }
}
