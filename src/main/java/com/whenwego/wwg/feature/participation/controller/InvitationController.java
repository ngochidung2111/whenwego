package com.whenwego.wwg.feature.participation.controller;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import com.whenwego.wwg.feature.event.Event;
import com.whenwego.wwg.feature.event.repository.EventRepository;
import com.whenwego.wwg.feature.identity.entity.User;
import com.whenwego.wwg.feature.identity.repository.UserRepository;
import com.whenwego.wwg.feature.identity.service.TokenSecretService;
import com.whenwego.wwg.feature.participation.EventMember;
import com.whenwego.wwg.feature.participation.Invitation;
import com.whenwego.wwg.feature.participation.repository.EventMemberRepository;
import com.whenwego.wwg.feature.participation.repository.InvitationRepository;

@RestController
public class InvitationController {
    private final EventRepository events;
    private final InvitationRepository invitations;
    private final EventMemberRepository members;
    private final UserRepository users;
    private final TokenSecretService tokens;

    public InvitationController(EventRepository events, InvitationRepository invitations, EventMemberRepository members,
            UserRepository users, TokenSecretService tokens) {
        this.events = events; this.invitations = invitations; this.members = members; this.users = users; this.tokens = tokens;
    }

    @PostMapping({ "/api/events/{eventId}/invitations", "/api/v1/events/{eventId}/invitations" })
    @Transactional
    public InvitationResponse create(Authentication auth, @PathVariable UUID eventId,
            @Valid @RequestBody InvitationRequest request) {
        User user = current(auth);
        Event event = event(eventId);
        if (!event.getHost().getId().equals(user.getId())) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        String token = tokens.generate();
        Invitation invitation = invitations.save(new Invitation(event, user, tokens.hash(token), request.invitedEmail(),
                Instant.now().plus(Duration.ofDays(7))));
        return new InvitationResponse(token, invitation.getExpiresAt(), event.getId());
    }

    @GetMapping({ "/api/invitations/{token}", "/api/v1/invitations/{token}" })
    @Transactional(readOnly = true)
    public Preview preview(@PathVariable String token) {
        Invitation invitation = valid(token);
        return new Preview(invitation.getEvent().getId(), invitation.getEvent().getTitle(),
                invitation.getInvitedEmail(), invitation.getExpiresAt(), invitation.getStatus());
    }

    @PostMapping({ "/api/invitations/{token}/accept", "/api/v1/invitations/{token}/accept" })
    @Transactional
    public void accept(Authentication auth, @PathVariable String token) {
        User user = current(auth);
        Invitation invitation = valid(token);
        if (invitation.getInvitedEmail() != null
                && !invitation.getInvitedEmail().equalsIgnoreCase(user.getEmail()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Invitation is for another email");
        if (members.findByEventIdAndUserId(invitation.getEvent().getId(), user.getId()).isEmpty())
            members.save(new EventMember(invitation.getEvent(), user, "MEMBER", "ACTIVE", Instant.now()));
        invitation.accept(Instant.now());
        invitations.save(invitation);
    }

    private Invitation valid(String raw) {
        Invitation invitation = invitations.findByTokenHash(tokens.hash(raw))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invitation not found"));
        if (!"PENDING".equals(invitation.getStatus()) || !invitation.getExpiresAt().isAfter(Instant.now()))
            throw new ResponseStatusException(HttpStatus.GONE, "Invitation is expired or no longer available");
        return invitation;
    }
    private Event event(UUID id) {
        return events.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));
    }
    private User current(Authentication auth) {
        if (auth == null || !auth.isAuthenticated()) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return users.findByEmailIgnoreCase(auth.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    public record InvitationRequest(@Email String invitedEmail) {}
    public record InvitationResponse(String token, Instant expiresAt, UUID eventId) {}
    public record Preview(UUID eventId, String title, String invitedEmail, Instant expiresAt, String status) {}
}
