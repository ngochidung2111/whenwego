package com.whenwego.wwg.feature.participation.controller;

import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.whenwego.wwg.feature.identity.repository.UserRepository;
import com.whenwego.wwg.feature.participation.GuestParticipant;
import com.whenwego.wwg.feature.participation.service.GuestAccessService;

@RestController
public class GuestAccessController {

    private static final String GUEST_TOKEN_HEADER = "X-Guest-Token";

    private final GuestAccessService guestAccessService;
    private final UserRepository userRepository;

    public GuestAccessController(GuestAccessService guestAccessService, UserRepository userRepository) {
        this.guestAccessService = guestAccessService;
        this.userRepository = userRepository;
    }

    @PostMapping({ "/api/events/{eventId}/guests", "/api/v1/events/{eventId}/guests" })
    public GuestAccessService.GuestToken create(
            @PathVariable UUID eventId,
            @Valid @RequestBody GuestRequest request) {
        return guestAccessService.createGuest(eventId, request.displayName());
    }

    @GetMapping({ "/api/guest-auth/me", "/api/v1/guest-auth/me" })
    public GuestResponse me(@RequestHeader(name = GUEST_TOKEN_HEADER, required = false) String token) {
        return toResponse(guestAccessService.authenticate(token));
    }

    @PostMapping({ "/api/guest-auth/claim", "/api/v1/guest-auth/claim" })
    public void claim(
            @RequestHeader(name = GUEST_TOKEN_HEADER, required = false) String token,
            Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        guestAccessService.claim(token, authentication.getName());
    }

    @DeleteMapping({ "/api/guest-auth/token", "/api/v1/guest-auth/token" })
    public void revoke(@RequestHeader(name = GUEST_TOKEN_HEADER, required = false) String token) {
        guestAccessService.revoke(token);
    }

    private GuestResponse toResponse(GuestParticipant guest) {
        String claimedEmail = guest.getClaimedByUser() == null
                ? null
                : userRepository.findById(guest.getClaimedByUser().getId()).map(value -> value.getEmail()).orElse(null);
        return new GuestResponse(guest.getId(), guest.getEvent().getId(), guest.getDisplayName(),
                guest.getTokenExpiresAt(), claimedEmail);
    }

    public record GuestRequest(@NotBlank @Size(max = 120) String displayName) {
    }

    public record GuestResponse(
            UUID id, UUID eventId, String displayName, java.time.Instant expiresAt, String claimedEmail) {
    }
}
