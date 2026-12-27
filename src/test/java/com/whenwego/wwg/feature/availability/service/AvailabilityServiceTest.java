package com.whenwego.wwg.feature.availability.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.whenwego.wwg.feature.availability.AvailabilityResponse;
import com.whenwego.wwg.feature.availability.controller.AvailabilityController;
import com.whenwego.wwg.feature.availability.repository.AvailabilityRepository;
import com.whenwego.wwg.feature.event.Event;
import com.whenwego.wwg.feature.event.repository.EventRepository;
import com.whenwego.wwg.feature.identity.repository.UserRepository;
import com.whenwego.wwg.feature.participation.EventMember;
import com.whenwego.wwg.feature.participation.repository.EventMemberRepository;

class AvailabilityServiceTest {
    private static final UUID EVENT_ID = UUID.randomUUID();
    private static final UUID PARTICIPANT_ID = UUID.randomUUID();
    private static final LocalDate START_DATE = LocalDate.of(2026, 12, 1);
    private static final LocalDate END_DATE = LocalDate.of(2026, 12, 2);

    @Test
    void defaultsUnansweredDatesToUnavailableAfterDeadline() {
        Event event = event(Instant.now().minusSeconds(1));
        EventMember participant = participant("ACTIVE");
        AvailabilityResponse answered = new AvailabilityResponse(event, participant, START_DATE, "all_day",
                "AVAILABLE", null);

        EventRepository events = mock(EventRepository.class);
        EventMemberRepository members = mock(EventMemberRepository.class);
        AvailabilityRepository responses = mock(AvailabilityRepository.class);
        when(events.findById(EVENT_ID)).thenReturn(Optional.of(event));
        when(members.findByEventId(EVENT_ID)).thenReturn(List.of(participant));
        when(responses.findByEvent_Id(EVENT_ID)).thenReturn(List.of(answered));

        AvailabilityService service = service(events, members, responses);
        List<AvailabilityService.AvailabilityView> result = service.list(EVENT_ID);

        assertEquals(2, result.size());
        assertEquals("AVAILABLE", result.get(0).status());
        AvailabilityService.AvailabilityView defaulted = result.get(1);
        assertEquals(END_DATE, defaulted.date());
        assertEquals("UNAVAILABLE", defaulted.status());
        assertTrue(defaulted.defaulted());
        assertEquals(PARTICIPANT_ID, defaulted.participantId());

        AvailabilityController controller = new AvailabilityController(service);
        AvailabilityController.Summary summary = controller.summary(EVENT_ID);
        assertEquals(1, summary.unavailable());
        assertEquals(1, summary.defaultedBusy());
    }

    @Test
    void doesNotDefaultUnansweredDatesBeforeDeadline() {
        Event event = event(Instant.now().plusSeconds(3600));
        EventMember participant = participant("ACTIVE");

        EventRepository events = mock(EventRepository.class);
        EventMemberRepository members = mock(EventMemberRepository.class);
        AvailabilityRepository responses = mock(AvailabilityRepository.class);
        when(events.findById(EVENT_ID)).thenReturn(Optional.of(event));
        when(members.findByEventId(EVENT_ID)).thenReturn(List.of(participant));
        when(responses.findByEvent_Id(EVENT_ID)).thenReturn(List.of());

        AvailabilityService service = service(events, members, responses);

        assertTrue(service.list(EVENT_ID).isEmpty());
    }

    private Event event(Instant deadline) {
        return new Event(null, "Event", null, START_DATE, END_DATE, 1, "UTC", deadline);
    }

    private EventMember participant(String status) {
        EventMember participant = mock(EventMember.class);
        when(participant.getId()).thenReturn(PARTICIPANT_ID);
        when(participant.getMembershipStatus()).thenReturn(status);
        return participant;
    }

    private AvailabilityService service(EventRepository events, EventMemberRepository members,
            AvailabilityRepository responses) {
        return new AvailabilityService(events, mock(UserRepository.class), members, responses);
    }
}
