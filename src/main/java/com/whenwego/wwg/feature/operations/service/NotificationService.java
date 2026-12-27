package com.whenwego.wwg.feature.operations.service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.whenwego.wwg.feature.identity.entity.User;
import com.whenwego.wwg.feature.operations.Notification;
import com.whenwego.wwg.feature.operations.repository.NotificationRepository;
import com.whenwego.wwg.feature.participation.EventMember;
import com.whenwego.wwg.feature.participation.repository.EventMemberRepository;

@Service
public class NotificationService {
    private final NotificationRepository notifications;
    private final EventMemberRepository eventMembers;

    public NotificationService(NotificationRepository notifications, EventMemberRepository eventMembers) {
        this.notifications = notifications;
        this.eventMembers = eventMembers;
    }

    @Transactional(readOnly = true)
    public List<Notification> list(User user) {
        return notifications.findByRecipientUserIdOrderByCreatedAtDesc(user.getId()).stream()
                .filter(notification -> canRead(user, notification))
                .toList();
    }

    @Transactional(readOnly = true)
    public long unreadCount(User user) {
        return list(user).stream()
                .filter(notification -> notification.getReadAt() == null)
                .count();
    }

    @Transactional
    public Notification markRead(UUID id, User user) {
        Notification notification = owned(id, user);
        notification.markRead(Instant.now());
        return notification;
    }

    @Transactional
    public int markAllRead(User user) {
        List<Notification> unread = list(user).stream()
                .filter(notification -> notification.getReadAt() == null)
                .toList();
        Instant now = Instant.now();
        unread.forEach(n -> n.markRead(now));
        return unread.size();
    }

    private Notification owned(UUID id, User user) {
        Notification notification = notifications.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found"));
        if (!canRead(user, notification))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found");
        return notification;
    }

    private boolean canRead(User user, Notification notification) {
        if (user == null || notification.getRecipientUser() == null
                || !notification.getRecipientUser().getId().equals(user.getId())) {
            return false;
        }
        if (notification.getEvent() == null) {
            return true;
        }
        if (notification.getEvent().getHost().getId().equals(user.getId())) {
            return true;
        }
        return eventMembers.findByEventIdAndUserId(notification.getEvent().getId(), user.getId())
                .map(EventMember::getMembershipStatus)
                .filter("ACTIVE"::equals)
                .isPresent();
    }
}
