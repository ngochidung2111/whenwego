package com.whenwego.wwg.feature.availability.controller;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.whenwego.wwg.feature.availability.service.AvailabilityService;

@RestController
@RequestMapping({ "/api", "/api/v1" })
public class AvailabilityController {
    private final AvailabilityService service;
    public AvailabilityController(AvailabilityService service) { this.service=service; }
    private String email(Authentication a) { return a.getName(); }
    @GetMapping("/events/{eventId}/availability") public List<AvailabilityService.AvailabilityView> list(@PathVariable UUID eventId) { return service.list(eventId); }
    @GetMapping("/availability/me") public List<AvailabilityService.AvailabilityView> mine(@RequestParam UUID eventId, Authentication a) { return service.mine(eventId,email(a)); }
    @PutMapping("/events/{eventId}/availability/me") public List<AvailabilityService.AvailabilityView> replace(@PathVariable UUID eventId, @RequestBody List<AvailabilityService.AvailabilityRequest> body, Authentication a) { return service.replace(eventId,email(a),body); }
    @GetMapping("/events/{eventId}/availability/summary") public Summary summary(@PathVariable UUID eventId) {
        List<AvailabilityService.AvailabilityView> all=service.list(eventId);
        return new Summary(all.stream().filter(x->"AVAILABLE".equals(x.status())).count(),
                all.stream().filter(x->"MAYBE".equals(x.status())).count(),
                all.stream().filter(x->"UNAVAILABLE".equals(x.status())).count(),
                all.stream().filter(AvailabilityService.AvailabilityView::defaulted).count());
    }
    public record Summary(long available, long maybe, long unavailable, long defaultedBusy) {}
}
