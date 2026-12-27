package com.whenwego.wwg.feature.planning.controller;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import com.whenwego.wwg.feature.identity.entity.User;
import com.whenwego.wwg.feature.identity.repository.UserRepository;
import com.whenwego.wwg.feature.planning.Activity;
import com.whenwego.wwg.feature.planning.service.ActivityService;

@RestController
@RequestMapping({ "/api/events/{eventId}/activities", "/api/v1/events/{eventId}/activities" })
public class ActivityController {
    private final ActivityService service;
    private final UserRepository users;
    public ActivityController(ActivityService service, UserRepository users) {
        this.service = service; this.users = users;
    }
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Response create(@PathVariable UUID eventId, Authentication auth, @Valid @RequestBody Request request) {
        return response(service.create(eventId, currentUser(auth), request.data()));
    }
    @GetMapping
    public List<Response> list(@PathVariable UUID eventId) {
        return service.list(eventId).stream().map(this::response).toList();
    }
    @GetMapping("/{activityId}")
    public Response get(@PathVariable UUID eventId, @PathVariable UUID activityId) {
        return response(service.get(eventId, activityId));
    }
    @PutMapping("/{activityId}")
    public Response update(@PathVariable UUID eventId, @PathVariable UUID activityId,
            Authentication auth, @Valid @RequestBody Request request) {
        return response(service.update(eventId, activityId, currentUser(auth), request.data()));
    }
    @DeleteMapping("/{activityId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID eventId, @PathVariable UUID activityId, Authentication auth) {
        service.delete(eventId, activityId, currentUser(auth));
    }
    private User currentUser(Authentication auth) {
        if (auth == null || !auth.isAuthenticated()) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return users.findByEmailIgnoreCase(auth.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }
    private Response response(Activity a) {
        return new Response(a.getId(), a.getEvent().getId(), a.getTitle(), a.getActivityDate(),
                a.getEventDay(), a.getStartTime(), a.getEndTime(), a.getNotes(), a.getSortOrder());
    }
    public record Request(@NotBlank @Size(max = 200) String title, LocalDate activityDate, Integer eventDay,
            LocalTime startTime, LocalTime endTime, @Size(max = 10000) String notes, Integer sortOrder) {
        ActivityService.ActivityData data() {
            return new ActivityService.ActivityData(title, activityDate, eventDay, startTime, endTime, notes,
                    sortOrder == null ? 0 : sortOrder);
        }
    }
    public record Response(UUID id, UUID eventId, String title, LocalDate activityDate, Integer eventDay,
            LocalTime startTime, LocalTime endTime, String notes, int sortOrder) {}
}
