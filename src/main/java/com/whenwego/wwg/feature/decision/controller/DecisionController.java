package com.whenwego.wwg.feature.decision.controller;
import java.util.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import com.whenwego.wwg.feature.event.Event;
import com.whenwego.wwg.feature.decision.DateFinderRun;
import com.whenwego.wwg.feature.decision.Poll;
import com.whenwego.wwg.feature.decision.PollOption;
import com.whenwego.wwg.feature.decision.Vote;
import com.whenwego.wwg.feature.decision.service.DecisionService;

@RestController
@RequestMapping({ "/api", "/api/v1" })
public class DecisionController {
    private final DecisionService service;
    public DecisionController(DecisionService service) { this.service=service; }
    @PostMapping("/events/{eventId}/date-finder/runs") public DateFinderRun run(@PathVariable UUID eventId,@RequestBody DecisionService.FinderRequest req,Authentication a){return service.runFinder(eventId,a.getName(),req);}
    @GetMapping("/events/{eventId}/date-finder/runs") public List<DateFinderRun> runs(@PathVariable UUID eventId){return service.runs(eventId);}
    @GetMapping("/events/{eventId}/date-finder/runs/{runId}") public DateFinderRun run(@PathVariable UUID eventId,@PathVariable UUID runId){return service.run(runId);}
    @PostMapping("/events/{eventId}/polls") public Poll create(@PathVariable UUID eventId,@RequestBody DecisionService.PollRequest req,Authentication a){return service.createPoll(eventId,a.getName(),req);}
    @GetMapping("/events/{eventId}/polls") public List<Poll> polls(@PathVariable UUID eventId){return service.polls(eventId);}
    @GetMapping("/polls/{pollId}") public PollDetails poll(@PathVariable UUID pollId){return new PollDetails(service.poll(pollId),service.pollOptions(pollId));}
    @PatchMapping("/polls/{pollId}") public Poll edit(@PathVariable UUID pollId,@RequestBody DecisionService.PollRequest req,Authentication a){return service.change(pollId,a.getName(),req);}
    @PostMapping("/polls/{pollId}/open") public Poll open(@PathVariable UUID pollId,Authentication a){return service.open(pollId,a.getName());}
    @PostMapping("/polls/{pollId}/close") public Poll close(@PathVariable UUID pollId,Authentication a){return service.close(pollId,a.getName());}
    @PutMapping("/polls/{pollId}/votes/me") public Vote vote(@PathVariable UUID pollId,@RequestBody VoteRequest req,Authentication a){return service.vote(pollId,a.getName(),req.optionId());}
    @GetMapping("/polls/{pollId}/results") public DecisionService.Results results(@PathVariable UUID pollId){return service.results(pollId);}
    @PostMapping("/events/{eventId}/confirm-date") public Event confirm(@PathVariable UUID eventId,@RequestBody DecisionService.ConfirmRequest req,Authentication a){return service.confirm(eventId,a.getName(),req);}
    @GetMapping("/events/{eventId}/confirmed-date") public ConfirmedDate confirmed(@PathVariable UUID eventId){Event e=service.confirmed(eventId);return new ConfirmedDate(e.getConfirmedStartDate(),e.getConfirmedEndDate());}
    @PostMapping("/events/{eventId}/reopen-voting") public Event reopen(@PathVariable UUID eventId,Authentication a){return service.reopen(eventId,a.getName());}
    public record VoteRequest(UUID optionId) {}
    public record PollDetails(Poll poll,List<PollOption> options) {}
    public record ConfirmedDate(java.time.LocalDate startDate,java.time.LocalDate endDate) {}
}
