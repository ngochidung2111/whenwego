package com.whenwego.wwg.feature.identity.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import com.whenwego.wwg.feature.identity.entity.Role;
import com.whenwego.wwg.feature.identity.entity.User;
import com.whenwego.wwg.feature.identity.entity.UserRole;
import com.whenwego.wwg.feature.identity.entity.Profile;
import com.whenwego.wwg.feature.identity.entity.RefreshSession;
import com.whenwego.wwg.feature.identity.repository.ProfileRepository;
import com.whenwego.wwg.feature.identity.repository.RefreshSessionRepository;
import com.whenwego.wwg.feature.identity.repository.RoleRepository;
import com.whenwego.wwg.feature.identity.repository.UserRepository;
import com.whenwego.wwg.feature.identity.repository.UserRoleRepository;
import com.whenwego.wwg.feature.identity.service.JwtService;
import com.whenwego.wwg.feature.identity.service.TokenSecretService;

@RestController
@RequestMapping({ "/api/auth", "/api/v1/auth" })
public class AuthController {

    private static final String DEFAULT_ROLE = "MEMBER";

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final RefreshSessionRepository refreshSessionRepository;
    private final ProfileRepository profileRepository;
    private final TokenSecretService tokenSecretService;

    public AuthController(
            UserRepository userRepository,
            RoleRepository roleRepository,
            UserRoleRepository userRoleRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtService jwtService,
            RefreshSessionRepository refreshSessionRepository,
            ProfileRepository profileRepository,
            TokenSecretService tokenSecretService) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.userRoleRepository = userRoleRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.refreshSessionRepository = refreshSessionRepository;
        this.profileRepository = profileRepository;
        this.tokenSecretService = tokenSecretService;
    }

    @PostMapping("/register")
    @Transactional
    public ResponseEntity<TokenResponse> register(@Valid @RequestBody RegisterRequest request) {
        String email = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email is already registered");
        }
        Role role = roleRepository.findByCode(DEFAULT_ROLE)
                .orElseGet(() -> roleRepository.save(new Role(DEFAULT_ROLE, "Standard user")));
        User user = userRepository.save(new User(
                email, passwordEncoder.encode(request.password()), "ACTIVE"));
        UserRole userRole = userRoleRepository.save(new UserRole(user, role, null));
        user.getRoles().add(userRole);
        profileRepository.save(new Profile(user, email.substring(0, email.indexOf('@'))));
        return ResponseEntity.status(HttpStatus.CREATED).body(issueTokens(user));
    }

    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.email().trim(), request.password()));
        UserDetails userDetails = (UserDetails) authentication.getPrincipal();
        User user = userRepository.findByEmailIgnoreCase(userDetails.getUsername())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        return issueTokens(user);
    }

    @PostMapping("/refresh")
    @Transactional
    public TokenResponse refresh(@Valid @RequestBody RefreshRequest request) {
        RefreshSession session = refreshSessionRepository.findByTokenHash(tokenSecretService.hash(request.refreshToken()))
                .filter(value -> value.isUsable(Instant.now()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid refresh token"));
        session.revoke(Instant.now());
        return issueTokens(session.getUser());
    }

    @PostMapping("/logout")
    @Transactional
    public ResponseEntity<Void> logout(@Valid @RequestBody RefreshRequest request) {
        refreshSessionRepository.findByTokenHash(tokenSecretService.hash(request.refreshToken()))
                .ifPresent(session -> session.revoke(Instant.now()));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<Void> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        // Password reset delivery is intentionally deferred until an email provider
        // is configured; do not disclose whether an address exists.
        userRepository.findByEmailIgnoreCase(request.email().trim().toLowerCase());
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/reset-password")
    @Transactional
    public ResponseEntity<Void> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        throw new ResponseStatusException(HttpStatus.NOT_IMPLEMENTED,
                "Password reset delivery is not configured");
    }

    @org.springframework.web.bind.annotation.GetMapping("/me")
    public MeResponse me(Authentication authentication) {
        User user = currentUser(authentication);
        return new MeResponse(user.getId(), user.getEmail(), user.getStatus(),
                user.getRoles().stream().map(value -> value.getRole().getCode()).toList());
    }

    private User currentUser(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        return userRepository.findByEmailIgnoreCase(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    private TokenResponse issueTokens(User user) {
        String refreshToken = tokenSecretService.generate();
        refreshSessionRepository.save(new RefreshSession(
                user, tokenSecretService.hash(refreshToken),
                Instant.now().plus(Duration.ofDays(30))));
        return new TokenResponse(jwtService.generateToken(user), refreshToken);
    }

    public record RegisterRequest(
            @Email @NotBlank String email,
            @NotBlank @Size(min = 8, max = 128) String password) {
    }

    public record LoginRequest(@Email @NotBlank String email, @NotBlank String password) {
    }

    public record TokenResponse(String accessToken, String refreshToken) {
    }

    public record RefreshRequest(@NotBlank String refreshToken) {
    }

    public record ForgotPasswordRequest(@Email @NotBlank String email) {
    }

    public record ResetPasswordRequest(
            @NotBlank String token,
            @NotBlank @Size(min = 8, max = 128) String newPassword) {
    }

    public record MeResponse(UUID id, String email, String status, java.util.List<String> roles) {
    }
}
