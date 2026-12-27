package com.whenwego.wwg.feature.identity.controller;

import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.whenwego.wwg.feature.identity.entity.Profile;
import com.whenwego.wwg.feature.identity.entity.User;
import com.whenwego.wwg.feature.identity.repository.ProfileRepository;
import com.whenwego.wwg.feature.identity.repository.UserRepository;

@RestController
@RequestMapping({ "/api/users/me", "/api/v1/users/me" })
public class ProfileController {

    private final UserRepository userRepository;
    private final ProfileRepository profileRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;

    public ProfileController(
            UserRepository userRepository,
            ProfileRepository profileRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager) {
        this.userRepository = userRepository;
        this.profileRepository = profileRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
    }

    @GetMapping
    public ProfileResponse get(Authentication authentication) {
        User user = currentUser(authentication);
        Profile profile = profileRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Profile not found"));
        return toResponse(user, profile);
    }

    @PutMapping
    @Transactional
    public ProfileResponse update(Authentication authentication, @Valid @RequestBody ProfileRequest request) {
        User user = currentUser(authentication);
        Profile profile = profileRepository.findByUserId(user.getId())
                .orElseGet(() -> new Profile(user, request.displayName()));
        profile.update(request.displayName(), request.avatarUrl(), request.locale());
        return toResponse(user, profileRepository.save(profile));
    }

    @PatchMapping("/password")
    @Transactional
    public void changePassword(Authentication authentication, @Valid @RequestBody PasswordRequest request) {
        User user = currentUser(authentication);
        authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(
                user.getEmail(), request.currentPassword()));
        user.changePassword(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
    }

    private User currentUser(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        return userRepository.findByEmailIgnoreCase(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    private ProfileResponse toResponse(User user, Profile profile) {
        return new ProfileResponse(user.getId(), user.getEmail(), profile.getDisplayName(),
                profile.getAvatarUrl(), profile.getLocale());
    }

    public record ProfileRequest(
            @NotBlank @Size(max = 120) String displayName,
            @Size(max = 2048) String avatarUrl,
            @NotBlank @Size(max = 10) String locale) {
    }

    public record PasswordRequest(
            @NotBlank String currentPassword,
            @NotBlank @Size(min = 8, max = 128) String newPassword) {
    }

    public record ProfileResponse(UUID id, @Email String email, String displayName, String avatarUrl, String locale) {
    }
}
