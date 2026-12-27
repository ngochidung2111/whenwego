package com.whenwego.wwg.feature.availability.ws;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.whenwego.wwg.feature.availability.service.AvailabilityService;
import com.whenwego.wwg.feature.availability.service.AvailabilityService.AvailabilityRequest;
import com.whenwego.wwg.feature.availability.service.AvailabilityService.AvailabilityView;
import com.whenwego.wwg.feature.identity.entity.Profile;
import com.whenwego.wwg.feature.identity.entity.User;
import com.whenwego.wwg.feature.identity.repository.ProfileRepository;
import com.whenwego.wwg.feature.identity.repository.UserRepository;
import com.whenwego.wwg.feature.identity.service.JwtService;
import com.whenwego.wwg.feature.identity.service.UserDetailsServiceImpl;
import com.whenwego.wwg.feature.participation.EventMember;
import com.whenwego.wwg.feature.participation.GuestParticipant;
import com.whenwego.wwg.feature.participation.repository.EventMemberRepository;
import com.whenwego.wwg.feature.participation.service.GuestAccessService;

@Component
public class AvailabilityWebSocketHandler extends TextWebSocketHandler {

    private final ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
    private final Map<UUID, Set<WebSocketSession>> eventRooms = new ConcurrentHashMap<>();
    private final Map<String, SessionInfo> sessionInfos = new ConcurrentHashMap<>();

    private final AvailabilityService availabilityService;
    private final JwtService jwtService;
    private final UserDetailsServiceImpl userDetailsService;
    private final UserRepository userRepository;
    private final ProfileRepository profileRepository;
    private final EventMemberRepository eventMemberRepository;
    private final GuestAccessService guestAccessService;

    public AvailabilityWebSocketHandler(
            AvailabilityService availabilityService,
            JwtService jwtService,
            UserDetailsServiceImpl userDetailsService,
            UserRepository userRepository,
            ProfileRepository profileRepository,
            EventMemberRepository eventMemberRepository,
            GuestAccessService guestAccessService) {
        this.availabilityService = availabilityService;
        this.jwtService = jwtService;
        this.userDetailsService = userDetailsService;
        this.userRepository = userRepository;
        this.profileRepository = profileRepository;
        this.eventMemberRepository = eventMemberRepository;
        this.guestAccessService = guestAccessService;
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        JsonNode root;
        try {
            root = mapper.readTree(message.getPayload());
        } catch (Exception ex) {
            return;
        }
        String type = root.path("type").asText("");
        switch (type) {
            case "AUTH" -> handleAuth(session, root);
            case "PING" -> handlePing(session);
            case "AVAILABILITY_SET" -> handleAvailabilitySet(session, root);
            default -> {
                // Ignore unknown message types
            }
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
        SessionInfo info = sessionInfos.remove(session.getId());
        if (info != null) {
            Set<WebSocketSession> room = eventRooms.get(info.eventId());
            if (room != null) {
                room.remove(session);
                if (room.isEmpty()) {
                    eventRooms.remove(info.eventId(), room);
                } else {
                    broadcastPresence(info.eventId());
                }
            }
        }
    }

    private void handleAuth(WebSocketSession session, JsonNode root) throws IOException {
        UUID eventId = parseUuid(root.path("eventId").asText(null));
        if (eventId == null) {
            eventId = extractEventIdFromUri(session);
        }
        if (eventId == null) {
            session.close(CloseStatus.POLICY_VIOLATION);
            return;
        }

        String accessToken = textOrNull(root.path("accessToken"));
        String guestToken = textOrNull(root.path("guestToken"));

        SessionInfo info = authenticate(eventId, accessToken, guestToken);
        if (info == null) {
            session.close(CloseStatus.POLICY_VIOLATION);
            return;
        }

        sessionInfos.put(session.getId(), info);
        Set<WebSocketSession> room = eventRooms.computeIfAbsent(eventId, k -> ConcurrentHashMap.newKeySet());
        room.add(session);

        List<AvailabilityView> snapshot = availabilityService.list(eventId);
        Map<String, Object> snapshotPayload = new LinkedHashMap<>();
        snapshotPayload.put("type", "AVAILABILITY_SNAPSHOT");
        snapshotPayload.put("eventId", eventId);
        snapshotPayload.put("items", snapshot);
        snapshotPayload.put("activeCount", room.size());
        snapshotPayload.put("timestamp", Instant.now().toString());
        sendJson(session, snapshotPayload);

        broadcastPresence(eventId);
    }

    private void handlePing(WebSocketSession session) throws IOException {
        Map<String, Object> pong = new LinkedHashMap<>();
        pong.put("type", "PONG");
        pong.put("timestamp", Instant.now().toString());
        sendJson(session, pong);
    }

    private void handleAvailabilitySet(WebSocketSession session, JsonNode root) throws IOException {
        SessionInfo info = sessionInfos.get(session.getId());
        if (info == null) {
            session.close(CloseStatus.POLICY_VIOLATION);
            return;
        }

        List<AvailabilityRequest> items = mapper.convertValue(
                root.path("items"),
                new TypeReference<List<AvailabilityRequest>>() {});
        if (items == null) {
            items = List.of();
        }

        if (info.email() != null) {
            availabilityService.replace(info.eventId(), info.email(), items);
        }
        List<AvailabilityView> updated = availabilityService.list(info.eventId());

        Set<WebSocketSession> room = eventRooms.getOrDefault(info.eventId(), Set.of());
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("type", "AVAILABILITY_UPDATED");
        payload.put("eventId", info.eventId());
        payload.put("participantId", info.participantId());
        payload.put("participantName", info.participantName());
        payload.put("items", updated);
        payload.put("activeCount", room.size());
        payload.put("timestamp", Instant.now().toString());

        broadcast(info.eventId(), payload);
    }

    private SessionInfo authenticate(UUID eventId, String accessToken, String guestToken) {
        if (accessToken != null && !accessToken.isBlank()) {
            try {
                String email = jwtService.extractUsername(accessToken);
                UserDetails userDetails = userDetailsService.loadUserByUsername(email);
                if (jwtService.isTokenValid(accessToken, userDetails)) {
                    User user = userRepository.findByEmailIgnoreCase(email).orElse(null);
                    if (user != null) {
                        EventMember member = eventMemberRepository.findByEventIdAndUserId(eventId, user.getId())
                                .orElse(null);
                        if (member != null) {
                            String name = profileRepository.findByUserId(user.getId())
                                    .map(Profile::getDisplayName)
                                    .filter(n -> !n.isBlank())
                                    .orElse(user.getEmail());
                            return new SessionInfo(eventId, member.getId(), name, user.getEmail());
                        }
                    }
                }
            } catch (Exception ignored) {
                // Fall through to guest token or reject
            }
        }

        if (guestToken != null && !guestToken.isBlank()) {
            try {
                GuestParticipant guest = guestAccessService.authenticate(guestToken);
                if (guest.getEvent().getId().equals(eventId)) {
                    return new SessionInfo(eventId, guest.getId(), guest.getDisplayName(), null);
                }
            } catch (Exception ignored) {
                // Reject
            }
        }
        return null;
    }

    private void broadcastPresence(UUID eventId) {
        Set<WebSocketSession> room = eventRooms.getOrDefault(eventId, Set.of());
        List<Map<String, Object>> participants = new ArrayList<>();
        for (WebSocketSession s : room) {
            SessionInfo info = sessionInfos.get(s.getId());
            if (info != null) {
                Map<String, Object> p = new LinkedHashMap<>();
                p.put("id", info.participantId());
                p.put("name", info.participantName());
                participants.add(p);
            }
        }
        Map<String, Object> presence = new LinkedHashMap<>();
        presence.put("type", "PRESENCE");
        presence.put("eventId", eventId);
        presence.put("activeCount", room.size());
        presence.put("participants", participants);
        broadcast(eventId, presence);
    }

    private void broadcast(UUID eventId, Map<String, Object> payload) {
        Set<WebSocketSession> room = eventRooms.get(eventId);
        if (room == null || room.isEmpty()) {
            return;
        }
        String json;
        try {
            json = mapper.writeValueAsString(payload);
        } catch (IOException ex) {
            return;
        }
        TextMessage message = new TextMessage(json);
        for (WebSocketSession s : room) {
            if (s.isOpen()) {
                synchronized (s) {
                    try {
                        s.sendMessage(message);
                    } catch (IOException ignored) {
                    }
                }
            }
        }
    }

    private void sendJson(WebSocketSession session, Map<String, Object> payload) throws IOException {
        if (!session.isOpen()) {
            return;
        }
        String json = mapper.writeValueAsString(payload);
        synchronized (session) {
            session.sendMessage(new TextMessage(json));
        }
    }

    private UUID extractEventIdFromUri(WebSocketSession session) {
        if (session.getUri() == null || session.getUri().getQuery() == null) {
            return null;
        }
        for (String param : session.getUri().getQuery().split("&")) {
            int idx = param.indexOf('=');
            if (idx > 0 && "eventId".equals(param.substring(0, idx))) {
                return parseUuid(param.substring(idx + 1));
            }
        }
        return null;
    }

    private UUID parseUuid(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return UUID.fromString(value.trim());
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private String textOrNull(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return null;
        }
        String text = node.asText();
        return text == null || text.isBlank() ? null : text;
    }

    private record SessionInfo(UUID eventId, UUID participantId, String participantName, String email) {
    }
}
