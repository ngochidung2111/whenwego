package com.whenwego.wwg.feature.participation.service;

import java.time.Duration;
import java.time.Instant;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.whenwego.wwg.feature.event.Event;
import com.whenwego.wwg.feature.event.repository.EventRepository;
import com.whenwego.wwg.feature.identity.entity.User;
import com.whenwego.wwg.feature.identity.repository.UserRepository;
import com.whenwego.wwg.feature.identity.service.TokenSecretService;
import com.whenwego.wwg.feature.participation.GuestParticipant;
import com.whenwego.wwg.feature.participation.repository.GuestParticipantRepository;

@Service
public class GuestAccessService {

    private final EventRepository eventRepository;
    private final GuestParticipantRepository guestRepository;
    private final UserRepository userRepository;
    private final TokenSecretService tokenSecretService;

    public GuestAccessService(
            EventRepository eventRepository,
            GuestParticipantRepository guestRepository,
            UserRepository userRepository,
            TokenSecretService tokenSecretService) {
        this.eventRepository = eventRepository;
        this.guestRepository = guestRepository;
        this.userRepository = userRepository;
        this.tokenSecretService = tokenSecretService;
    }

    @Transactional
    public GuestToken createGuest(java.util.UUID eventId, String displayName) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));
        String token = tokenSecretService.generate();
        Instant expiresAt = Instant.now().plus(Duration.ofDays(7));
        guestRepository.save(new GuestParticipant(event, displayName.trim(),
                tokenSecretService.hash(token), expiresAt));
        return new GuestToken(token, expiresAt);
    }

    @Transactional(readOnly = true)
    public GuestParticipant authenticate(String token) {
        if (token == null || token.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Guest token is required");
        }
        GuestParticipant guest = guestRepository.findByAccessTokenHash(tokenSecretService.hash(token))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid guest token"));
        if (!guest.isUsable(Instant.now())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Guest token is expired or revoked");
        }
        return guest;
    }

    @Transactional
    public void claim(String token, String email) {
        GuestParticipant guest = authenticate(token);
        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated user not found"));
        guest.claim(user, Instant.now());
        guestRepository.save(guest);
    }

    @Transactional
    public void revoke(String token) {
        GuestParticipant guest = authenticate(token);
        guest.revoke(Instant.now());
        guestRepository.save(guest);
    }

    public record GuestToken(String token, Instant expiresAt) {
    }
}
