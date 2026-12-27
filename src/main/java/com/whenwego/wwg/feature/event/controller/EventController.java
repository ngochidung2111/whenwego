package com.whenwego.wwg.feature.event.controller;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import com.whenwego.wwg.feature.identity.entity.User;
import com.whenwego.wwg.feature.identity.repository.UserRepository;
import com.whenwego.wwg.feature.event.Event;
import com.whenwego.wwg.feature.event.repository.EventRepository;
import com.whenwego.wwg.feature.participation.EventMember;
import com.whenwego.wwg.feature.participation.GuestParticipant;
import com.whenwego.wwg.feature.participation.repository.EventMemberRepository;
import com.whenwego.wwg.feature.participation.repository.GuestParticipantRepository;

@RestController
@RequestMapping({ "/api/events", "/api/v1/events" })
public class EventController {
    private final EventRepository events;
    private final UserRepository users;
    private final EventMemberRepository members;
    private final GuestParticipantRepository guests;

    public EventController(EventRepository events, UserRepository users, EventMemberRepository members,
            GuestParticipantRepository guests) {
        this.events = events; this.users = users; this.members = members; this.guests = guests;
    }

    @PostMapping
    @Transactional
    public EventResponse create(Authentication auth, @Valid @RequestBody EventRequest request) {
        User user = currentUser(auth);
        validateDates(request);
        Event event = events.save(new Event(user, request.title(), request.description(), request.startDate(),
                request.endDate(), request.durationDays(), request.timezone(), request.availabilityDeadline()));
        members.save(new EventMember(event, user, "HOST", "ACTIVE", Instant.now()));
        return response(event);
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<EventResponse> list(Authentication auth) {
        User user = currentUser(auth);
        return events.findAccessibleByUserId(user.getId()).stream()
                .map(this::response).toList();
    }

    @GetMapping("/{eventId}")
    @Transactional(readOnly = true)
    public EventResponse get(Authentication auth, @PathVariable UUID eventId) {
        Event event = accessible(eventId, currentUser(auth));
        return response(event);
    }

    @PutMapping("/{eventId}")
    @Transactional
    public EventResponse update(Authentication auth, @PathVariable UUID eventId,
            @Valid @RequestBody EventRequest request) {
        Event event = owned(eventId, currentUser(auth));
        validateDates(request);
        event.update(request.title(), request.description(), request.startDate(), request.endDate(),
                request.durationDays(), request.timezone(), request.availabilityDeadline());
        return response(event);
    }

    @PatchMapping("/{eventId}/status")
    @Transactional
    public EventResponse status(Authentication auth, @PathVariable UUID eventId, @Valid @RequestBody StatusRequest request) {
        Event event = owned(eventId, currentUser(auth));
        if (!List.of("DRAFT", "COLLECTING_AVAILABILITY", "VOTING", "CONFIRMED", "PLANNING", "COMPLETED", "CANCELLED")
                .contains(request.status())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid event status");
        event.changeStatus(request.status());
        return response(event);
    }

    @DeleteMapping("/{eventId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void delete(Authentication auth, @PathVariable UUID eventId) {
        owned(eventId, currentUser(auth)).changeStatus("CANCELLED");
    }

    @GetMapping("/{eventId}/members")
    @Transactional(readOnly = true)
    public List<MemberResponse> memberList(Authentication auth, @PathVariable UUID eventId) {
        Event event = accessible(eventId, currentUser(auth));
        List<MemberResponse> result = new ArrayList<>();
        for (EventMember member : members.findByEventId(event.getId())) {
            result.add(new MemberResponse(member.getId(), member.getUser().getId(), null,
                    member.getUser().getEmail(), member.getRole(), member.getMembershipStatus()));
        }
        for (GuestParticipant guest : guests.findByEventId(event.getId())) {
            result.add(new MemberResponse(guest.getId(), null, guest.getDisplayName(), null, "GUEST",
                    guest.getRevokedAt() == null ? "ACTIVE" : "REVOKED"));
        }
        return result;
    }

    @DeleteMapping("/{eventId}/members/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void leave(Authentication auth, @PathVariable UUID eventId) {
        User user = currentUser(auth);
        EventMember member = members.findByEventIdAndUserId(eventId, user.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Membership not found"));
        if ("HOST".equals(member.getRole())) throw new ResponseStatusException(HttpStatus.CONFLICT, "Host cannot leave");
        members.delete(member);
    }

    @DeleteMapping("/{eventId}/members/{memberId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void remove(Authentication auth, @PathVariable UUID eventId, @PathVariable UUID memberId) {
        Event event = owned(eventId, currentUser(auth));
        EventMember member = members.findById(memberId).orElse(null);
        if (member != null && member.getEvent().getId().equals(event.getId())) {
            if ("HOST".equals(member.getRole())) throw new ResponseStatusException(HttpStatus.CONFLICT, "Host cannot be removed");
            members.delete(member);
            return;
        }
        GuestParticipant guest = guests.findById(memberId)
                .filter(g -> g.getEvent().getId().equals(event.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Member not found"));
        guest.revoke(Instant.now());
        guests.save(guest);
    }

    private Event accessible(UUID id, User user) {
        Event event = events.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));
        if (!event.getHost().getId().equals(user.getId()) && members.findByEventIdAndUserId(id, user.getId()).isEmpty())
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        return event;
    }
    private Event owned(UUID id, User user) {
        Event event = events.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));
        if (!event.getHost().getId().equals(user.getId())) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        return event;
    }
    private User currentUser(Authentication auth) {
        if (auth == null || !auth.isAuthenticated()) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return users.findByEmailIgnoreCase(auth.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }
    private void validateDates(EventRequest r) {
        if (r.endDate().isBefore(r.startDate())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "endDate must not precede startDate");
    }
    private EventResponse response(Event e) {
        return new EventResponse(e.getId(), e.getHost().getId(), e.getTitle(), e.getDescription(), e.getStatus(),
                e.getStartDate(), e.getEndDate(), e.getDurationDays(), e.getTimezone(), e.getAvailabilityDeadline());
    }

    public record EventRequest(@NotBlank @Size(max = 200) String title, @Size(max = 10000) String description,
            @NotNull LocalDate startDate, @NotNull LocalDate endDate, @Min(1) int durationDays,
            @NotBlank @Size(max = 64) String timezone, Instant availabilityDeadline) {}
    public record StatusRequest(@NotBlank String status) {}
    public record EventResponse(UUID id, UUID hostId, String title, String description, String status,
            LocalDate startDate, LocalDate endDate, int durationDays, String timezone, Instant availabilityDeadline) {}
    public record MemberResponse(UUID id, UUID userId, String displayName, String email, String role, String status) {}
}
