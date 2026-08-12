package com.career.architect.controller;

import com.career.architect.entity.User;
import com.career.architect.repository.UserRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/user")
@SuppressWarnings("null")
public class UserController {

    private final UserRepository userRepository;

    public UserController(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    // ── GET by ID ──────────────────────────────────────────────────────────
    @GetMapping("/profile/{userId}")
    public ResponseEntity<User> getProfile(@PathVariable long userId) {
        return userRepository.findById(userId)
                .map(ResponseEntity::ok)
                .<ResponseEntity<User>>map(r -> r)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    // ── GET by email (fallback when frontend id is missing) ────────────────
    @GetMapping("/profile/email/{email}")
    public ResponseEntity<User> getProfileByEmail(@PathVariable String email) {
        return userRepository.findByEmail(email.toLowerCase())
                .map(user -> ResponseEntity.ok(user))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    // ── PUT by ID ──────────────────────────────────────────────────────────
    @PutMapping("/profile/{userId}")
    public ResponseEntity<User> updateProfile(@PathVariable long userId, @RequestBody User profileData) {
        return userRepository.findById(userId)
                .map(user -> {
                    applyProfile(user, profileData);
                    return ResponseEntity.ok(userRepository.save(user));
                })
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    // ── PUT by email ───────────────────────────────────────────────────────
    @PutMapping("/profile/email/{email}")
    public ResponseEntity<User> updateProfileByEmail(@PathVariable String email, @RequestBody User profileData) {
        return userRepository.findByEmail(email.toLowerCase())
                .map(user -> {
                    applyProfile(user, profileData);
                    return ResponseEntity.ok(userRepository.save(user));
                })
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    // ── Shared helper ──────────────────────────────────────────────────────
    private void applyProfile(User user, User src) {
        if (src.getName()            != null) user.setName(src.getName());
        if (src.getBio()             != null) user.setBio(src.getBio());
        if (src.getTitle()           != null) user.setTitle(src.getTitle());
        if (src.getSkills()          != null) user.setSkills(src.getSkills());
        if (src.getExperienceLevel() != null) user.setExperienceLevel(src.getExperienceLevel());
        if (src.getTargetRole()      != null) user.setTargetRole(src.getTargetRole());
        if (src.getGithubUrl()       != null) user.setGithubUrl(src.getGithubUrl());
        if (src.getLinkedinUrl()     != null) user.setLinkedinUrl(src.getLinkedinUrl());
    }
}
