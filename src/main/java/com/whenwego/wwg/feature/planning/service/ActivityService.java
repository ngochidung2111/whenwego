package com.whenwego.wwg.feature.planning.service;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.whenwego.wwg.feature.event.Event;
import com.whenwego.wwg.feature.event.repository.EventRepository;
import com.whenwego.wwg.feature.planning.Activity;
import com.whenwego.wwg.feature.planning.repository.ActivityRepository;
import com.whenwego.wwg.feature.identity.entity.User;

@Service
public class ActivityService {
    private final ActivityRepository activities;
    private final EventRepository events;

    public ActivityService(ActivityRepository activities, EventRepository events) {
        this.activities = activities;
        this.events = events;
    }

    @Transactional
    public Activity create(UUID eventId, User user, ActivityData data) {
        Event event = event(eventId);
        requireHost(event, user);
        return activities.save(new Activity(event, data.title(), data.activityDate(), data.eventDay(),
                data.startTime(), data.endTime(), data.notes(), data.sortOrder()));
    }

    @Transactional(readOnly = true)
    public List<Activity> list(UUID eventId) {
        if (!events.existsById(eventId)) throw notFound("Event not found");
        return activities.findAllByEventIdOrderBySortOrderAscActivityDateAscStartTimeAsc(eventId);
    }

    @Transactional(readOnly = true)
    public Activity get(UUID eventId, UUID activityId) {
        Activity activity = activity(activityId);
        if (!activity.getEvent().getId().equals(eventId)) throw notFound("Activity not found");
        return activity;
    }

    @Transactional
    public Activity update(UUID eventId, UUID activityId, User user, ActivityData data) {
        Activity activity = get(eventId, activityId);
        requireHost(activity.getEvent(), user);
        activity.update(data.title(), data.activityDate(), data.eventDay(), data.startTime(),
                data.endTime(), data.notes(), data.sortOrder());
        return activity;
    }

    @Transactional
    public void delete(UUID eventId, UUID activityId, User user) {
        Activity activity = get(eventId, activityId);
        requireHost(activity.getEvent(), user);
        activities.delete(activity);
    }

    private Event event(UUID id) {
        return events.findById(id).orElseThrow(() -> notFound("Event not found"));
    }
    private Activity activity(UUID id) {
        return activities.findById(id).orElseThrow(() -> notFound("Activity not found"));
    }
    private void requireHost(Event event, User user) {
        if (event.getHost() == null || !event.getHost().getId().equals(user.getId()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the event host may manage activities");
    }
    private ResponseStatusException notFound(String message) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, message);
    }

    public record ActivityData(String title, java.time.LocalDate activityDate, Integer eventDay,
            java.time.LocalTime startTime, java.time.LocalTime endTime, String notes, int sortOrder) {}
}
