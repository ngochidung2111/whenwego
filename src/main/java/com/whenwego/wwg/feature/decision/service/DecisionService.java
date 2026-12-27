package com.whenwego.wwg.feature.decision.service;

import java.time.*;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.whenwego.wwg.feature.availability.*;
import com.whenwego.wwg.feature.availability.repository.AvailabilityRepository;
import com.whenwego.wwg.feature.event.*;
import com.whenwego.wwg.feature.event.repository.EventRepository;
import com.whenwego.wwg.feature.decision.DateFinderRun;
import com.whenwego.wwg.feature.decision.Poll;
import com.whenwego.wwg.feature.decision.PollOption;
import com.whenwego.wwg.feature.decision.Vote;
import com.whenwego.wwg.feature.decision.repository.DateFinderRunRepository;
import com.whenwego.wwg.feature.decision.repository.PollOptionRepository;
import com.whenwego.wwg.feature.decision.repository.PollRepository;
import com.whenwego.wwg.feature.decision.repository.VoteRepository;
import com.whenwego.wwg.feature.identity.entity.User;
import com.whenwego.wwg.feature.identity.repository.UserRepository;
import com.whenwego.wwg.feature.participation.*;
import com.whenwego.wwg.feature.participation.repository.EventMemberRepository;

@Service
public class DecisionService {
    private final EventRepository events;
    private final UserRepository users;
    private final EventMemberRepository members;
    private final AvailabilityRepository availability;
    private final DateFinderRunRepository runs;
    private final PollRepository polls;
    private final PollOptionRepository options;
    private final VoteRepository votes;
    private final ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();

    public DecisionService(EventRepository events, UserRepository users, EventMemberRepository members,
            AvailabilityRepository availability,
            DateFinderRunRepository runs, PollRepository polls, PollOptionRepository options, VoteRepository votes) {
        this.events = events;
        this.users = users;
        this.members = members;
        this.availability = availability;
        this.runs = runs;
        this.polls = polls;
        this.options = options;
        this.votes = votes;
    }

    private Event event(UUID id) {
        return events.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));
    }

    private User user(String email) {
        return users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    private EventMember member(UUID eventId, String email) {
        return members.findByEventIdAndUserId(eventId, user(email).getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Not a participant"));
    }

    private void host(Event e, String email) {
        if (!e.getHost().getId().equals(user(email).getId()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Host permission required");
    }

    private String json(Object value) {
        try {
            return mapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    @Transactional
    public DateFinderRun runFinder(UUID eventId, String email, FinderRequest req) {
        Event e = event(eventId);
        host(e, email);
        EventMember requester = member(eventId, email);
        int duration = req.durationDays() == null ? e.getDurationDays() : req.durationDays();
        LocalDate from = req.from() == null ? e.getStartDate() : req.from(),
                to = req.to() == null ? e.getEndDate() : req.to();
        List<Map<String, Object>> ranked = new ArrayList<>();
        var eventAvailability = availability.findAll().stream()
                .filter(a -> a.getEventMember().getEvent().getId().equals(eventId)).toList();
        if (e.getMembers().isEmpty())
            ranked = List.of();
        else
            for (LocalDate start = from; !start.plusDays(duration - 1).isAfter(to); start = start.plusDays(1)) {
                LocalDate end = start.plusDays(duration - 1);
                final LocalDate s = start;
                long available = eventAvailability.stream()
                        .filter(a -> !a.getDate().isBefore(s) && !a.getDate().isAfter(end)
                                && "AVAILABLE".equals(a.getStatus()))
                        .map(a -> a.getEventMember().getId()).distinct().count();
                long maybe = eventAvailability.stream()
                        .filter(a -> !a.getDate().isBefore(s) && !a.getDate().isAfter(end)
                                && "MAYBE".equals(a.getStatus()))
                        .map(a -> a.getEventMember().getId()).distinct().count();
                ranked.add(Map.of("startDate", start, "endDate", end, "available", available, "maybe", maybe,
                        "expectedAttendance", available + maybe * .5, "explanation",
                        available + " available, " + maybe + " maybe"));
            }
        ranked.sort(
                (a, b) -> Double.compare((Double) b.get("expectedAttendance"), (Double) a.get("expectedAttendance")));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("outcome",
                e.getMembers().isEmpty() ? "NO_PARTICIPANTS" : ranked.isEmpty() ? "RANGE_TOO_SHORT" : "OK");
        result.put("windows", ranked);
        return runs.save(new DateFinderRun(e, requester, "phase-2", json(req), json(result)));
    }

    public List<DateFinderRun> runs(UUID eventId) {
        event(eventId);
        return runs.findByEventIdOrderByCreatedAtDesc(eventId);
    }

    public DateFinderRun run(UUID id) {
        return runs.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Run not found"));
    }

    @Transactional
    public Poll createPoll(UUID eventId, String email, PollRequest req) {
        Event e = event(eventId);
        host(e, email);
        Poll p = polls.save(new Poll(e, user(email), req.title(), req.votingDeadline(), req.quorumMinVotes()));
        int rank = 1;
        for (DateWindow w : req.options()) {
            if (w.startDate().isAfter(w.endDate()) || w.startDate().isBefore(e.getStartDate())
                    || w.endDate().isAfter(e.getEndDate()))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid poll option");
            options.save(new PollOption(p, w.startDate(), w.endDate(), rank++));
        }
        return p;
    }

    public List<Poll> polls(UUID eventId) {
        event(eventId);
        return polls.findByEventIdOrderByCreatedAtDesc(eventId);
    }

    public Poll poll(UUID id) {
        return polls.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Poll not found"));
    }

    public List<PollOption> pollOptions(UUID id) {
        poll(id);
        return options.findByPollIdOrderByRankPosition(id);
    }

    @Transactional
    public Poll change(UUID id, String email, PollRequest req) {
        Poll p = poll(id);
        host(p.getEvent(), email);
        if (!"DRAFT".equals(p.getStatus()))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only draft polls can be edited");
        p.updateDraft(req.title(), req.votingDeadline(), req.quorumMinVotes());
        return p;
    }

    @Transactional
    public Poll open(UUID id, String email) {
        Poll p = poll(id);
        host(p.getEvent(), email);
        if (!"DRAFT".equals(p.getStatus()))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Invalid poll transition");
        if (p.getVotingDeadline() != null && p.getVotingDeadline().isBefore(Instant.now()))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Poll deadline has passed");
        p.open();
        return p;
    }

    @Transactional
    public Poll close(UUID id, String email) {
        Poll p = poll(id);
        host(p.getEvent(), email);
        if (!"OPEN".equals(p.getStatus()))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Invalid poll transition");
        p.close(Instant.now());
        return p;
    }

    @Transactional
    public Vote vote(UUID id, String email, UUID optionId) {
        Poll p = poll(id);
        if (!"OPEN".equals(p.getStatus()))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Poll is not open");
        EventMember m = member(p.getEvent().getId(), email);
        PollOption o = options.findByIdAndPollId(optionId, id).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Option does not belong to poll"));
        Vote v = votes.findByPollIdAndEventMemberId(id, m.getId()).orElseGet(() -> new Vote(p, o, m));
        v.replaceOption(o);
        return votes.save(v);
    }

    public Results results(UUID id) {
        Poll p = poll(id);
        List<Vote> all = votes.findByPollId(id);
        Map<UUID, Long> totals = all.stream()
                .collect(Collectors.groupingBy(v -> v.getPollOption().getId(), Collectors.counting()));
        return new Results(all.size() >= p.getQuorumMinVotes(), totals, all.size());
    }

    @Transactional
    public Event confirm(UUID id, String email, ConfirmRequest req) {
        Event e = event(id);
        host(e, email);
        if (req.startDate().isBefore(e.getStartDate()) || req.endDate().isAfter(e.getEndDate())
                || req.startDate().isAfter(req.endDate()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid confirmed date");
        e.confirm(req.startDate(), req.endDate(), user(email), Instant.now());
        e.changeStatus("CONFIRMED");
        return e;
    }

    @Transactional
    public Event reopen(UUID id, String email) {
        Event e = event(id);
        host(e, email);
        if (!"CONFIRMED".equals(e.getStatus()))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only confirmed events can reopen voting");
        e.changeStatus("VOTING");
        return e;
    }

    public Event confirmed(UUID id) {
        return event(id);
    }

    public record FinderRequest(Integer durationDays, LocalDate from, LocalDate to, String rankingMode,
            Integer minimumAttendance) {
    }

    public record DateWindow(LocalDate startDate, LocalDate endDate) {
    }

    public record PollRequest(String title, Instant votingDeadline, int quorumMinVotes, List<DateWindow> options) {
        public PollRequest {
            if (options == null)
                options = List.of();
        }
    }

    public record ConfirmRequest(LocalDate startDate, LocalDate endDate) {
    }

    public record Results(boolean quorumMet, Map<UUID, Long> totals, int totalVotes) {
    }
}
