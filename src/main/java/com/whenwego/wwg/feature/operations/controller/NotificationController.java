package com.whenwego.wwg.feature.operations.controller;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import com.whenwego.wwg.feature.identity.entity.User;
import com.whenwego.wwg.feature.identity.repository.UserRepository;
import com.whenwego.wwg.feature.operations.Notification;
import com.whenwego.wwg.feature.operations.service.NotificationService;

@RestController
@RequestMapping({ "/api/notifications", "/api/v1/notifications" })
public class NotificationController {
    private final NotificationService service;
    private final UserRepository users;
    public NotificationController(NotificationService service, UserRepository users) {
        this.service = service; this.users = users;
    }
    @GetMapping
    public List<Response> list(Authentication auth) {
        return service.list(currentUser(auth)).stream().map(this::response).toList();
    }
    @GetMapping("/unread-count")
    public UnreadCount unreadCount(Authentication auth) {
        return new UnreadCount(service.unreadCount(currentUser(auth)));
    }
    @PatchMapping("/{notificationId}/read")
    public Response markRead(@PathVariable UUID notificationId, Authentication auth) {
        return response(service.markRead(notificationId, currentUser(auth)));
    }
    @PostMapping("/read-all")
    public ReadAllResponse markAllRead(Authentication auth) {
        return new ReadAllResponse(service.markAllRead(currentUser(auth)));
    }
    private User currentUser(Authentication auth) {
        if (auth == null || !auth.isAuthenticated()) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return users.findByEmailIgnoreCase(auth.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }
    private Response response(Notification n) {
        return new Response(n.getId(), n.getEvent() == null ? null : n.getEvent().getId(),
                n.getType(), n.getPayload(), n.getReadAt(), n.getDeliveryStatus(), n.getCreatedAt());
    }
    public record Response(UUID id, UUID eventId, String type, String payload, Instant readAt,
            String deliveryStatus, Instant createdAt) {}
    public record UnreadCount(long count) {}
    public record ReadAllResponse(int markedRead) {}
}
