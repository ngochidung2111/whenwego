package com.whenwego.wwg.feature.availability.service;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.whenwego.wwg.feature.event.Event;
import com.whenwego.wwg.feature.event.repository.EventRepository;
import com.whenwego.wwg.feature.availability.AvailabilityResponse;
import com.whenwego.wwg.feature.availability.repository.AvailabilityRepository;
import com.whenwego.wwg.feature.identity.entity.User;
import com.whenwego.wwg.feature.identity.repository.UserRepository;
import com.whenwego.wwg.feature.participation.EventMember;
import com.whenwego.wwg.feature.participation.repository.EventMemberRepository;

@Service
public class AvailabilityService {
    private final EventRepository events; private final UserRepository users;
    private final EventMemberRepository members; private final AvailabilityRepository responses;
    public AvailabilityService(EventRepository events, UserRepository users, EventMemberRepository members, AvailabilityRepository responses) {
        this.events=events; this.users=users; this.members=members; this.responses=responses;
    }
    private Event event(UUID id) { return events.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found")); }
    private EventMember member(UUID eventId, String email) {
        User user=users.findByEmailIgnoreCase(email).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        return members.findByEventIdAndUserId(eventId, user.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Not an event participant"));
    }
    @Transactional(readOnly=true)
    public List<AvailabilityView> list(UUID eventId) {
        Event event = event(eventId);
        return withDefaults(event, responses.findByEvent_Id(eventId), members.findByEventId(eventId));
    }

    @Transactional(readOnly=true)
    public List<AvailabilityView> mine(UUID eventId, String email) {
        Event event = event(eventId);
        EventMember participant = member(eventId, email);
        return withDefaults(event, responses.findByEvent_IdAndEventMember_Id(eventId, participant.getId()),
                List.of(participant));
    }

    private List<AvailabilityView> withDefaults(Event event, List<AvailabilityResponse> existing,
            List<EventMember> participants) {
        List<AvailabilityView> result = new ArrayList<>(existing.size());
        Set<ParticipantDate> answered = new HashSet<>();
        for (AvailabilityResponse response : existing) {
            UUID participantId = response.getEventMemberId();
            answered.add(new ParticipantDate(participantId, response.getDate()));
            result.add(new AvailabilityView(response.getId(), response.getEventId(), participantId, participantId,
                    response.getDate(), response.getSlot(), response.getStatus(), response.getNote(),
                    response.getCreatedAt(), response.getUpdatedAt(), false));
        }

        Instant deadline = event.getAvailabilityDeadline();
        if (deadline == null || deadline.isAfter(Instant.now())) {
            return result;
        }

        for (EventMember participant : participants) {
            if (!"ACTIVE".equals(participant.getMembershipStatus())) {
                continue;
            }
            LocalDate date = event.getStartDate();
            while (true) {
                if (!answered.contains(new ParticipantDate(participant.getId(), date))) {
                    result.add(new AvailabilityView(null, event.getId(), participant.getId(), participant.getId(),
                            date, "all_day", "UNAVAILABLE", null, null, null, true));
                }
                if (date.equals(event.getEndDate())) {
                    break;
                }
                date = date.plusDays(1);
            }
        }
        return result;
    }

    @Transactional public List<AvailabilityView> replace(UUID eventId, String email, List<AvailabilityRequest> request) {
        Event event=event(eventId); EventMember member=member(eventId,email);
        if (event.getAvailabilityDeadline()!=null && !event.getAvailabilityDeadline().isAfter(Instant.now()))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Availability deadline has passed");
        java.util.Map<String, AvailabilityResponse> existing = new java.util.HashMap<>();
        for (AvailabilityResponse r : responses.findByEvent_IdAndEventMember_Id(eventId, member.getId())) {
            existing.put(r.getDate() + "|" + r.getSlot(), r);
        }
        java.util.List<AvailabilityResponse> toSave = new java.util.ArrayList<>(request.size());
        for (AvailabilityRequest item: request) {
            if (item.date()==null || item.date().isBefore(event.getStartDate()) || item.date().isAfter(event.getEndDate()))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Date is outside the event range");
            String slot=item.slot()==null ? "all_day" : item.slot();
            if (!List.of("AVAILABLE","MAYBE","UNAVAILABLE").contains(item.status()))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid availability status");
            AvailabilityResponse current = existing.get(item.date() + "|" + slot);
            if (current != null) {
                current.update(item.status(), item.note());
                toSave.add(current);
            } else {
                toSave.add(new AvailabilityResponse(event, member, item.date(), slot, item.status(), item.note()));
            }
        }
        responses.saveAll(toSave);
        return mine(eventId,email);
    }
    public record AvailabilityRequest(LocalDate date, String slot, String status, String note) {}
    public record AvailabilityView(UUID id, UUID eventId, UUID eventMemberId, UUID participantId, LocalDate date,
            String slot, String status, String note, Instant createdAt, Instant updatedAt, boolean defaulted) {}
    private record ParticipantDate(UUID participantId, LocalDate date) {}
}
