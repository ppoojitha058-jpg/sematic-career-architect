package com.career.architect.controller;

import com.career.architect.entity.UserProgress;
import com.career.architect.repository.InterviewRepository;
import com.career.architect.repository.ResumeRepository;
import com.career.architect.repository.RoadmapCacheRepository;
import com.career.architect.repository.UserProgressRepository;
import com.career.architect.security.AuthContext;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final UserProgressRepository userProgressRepository;
    private final InterviewRepository interviewRepository;
    private final ResumeRepository resumeRepository;
    private final RoadmapCacheRepository roadmapCacheRepository;
    private final AuthContext authContext;

    public DashboardController(UserProgressRepository userProgressRepository,
                               InterviewRepository interviewRepository,
                               ResumeRepository resumeRepository,
                               RoadmapCacheRepository roadmapCacheRepository,
                               AuthContext authContext) {
        this.userProgressRepository = userProgressRepository;
        this.interviewRepository = interviewRepository;
        this.resumeRepository = resumeRepository;
        this.roadmapCacheRepository = roadmapCacheRepository;
        this.authContext = authContext;
    }

    @GetMapping("/metrics")
    public ResponseEntity<Map<String, Object>> getMetrics() {
        Long rawUserId = authContext.getCurrentUserId();
        final Long userId = rawUserId != null ? rawUserId : 1L;

        UserProgress progress = userProgressRepository.findTopByUserId(userId)
                .orElseGet(() -> {
                    UserProgress p = new UserProgress();
                    p.setUserId(userId);
                    p.setReadinessScore(0);
                    p.setInterviewsCompleted(0);
                    p.setSkillsMastered(0);
                    return userProgressRepository.save(p);
                });

        // Dynamic metrics from real data
        long interviewsCount = interviewRepository.findByUserIdOrderByDateTakenDesc(userId).size();
        boolean hasResume = resumeRepository.findTopByOrderByUpdatedAtDesc().isPresent();
        long roadmapCount = roadmapCacheRepository.count();

        // Update progress with real interview count
        progress.setInterviewsCompleted((int) interviewsCount);
        if (progress.getReadinessScore() == 0 && hasResume) {
            progress.setReadinessScore(25); // Base score for having a resume
        }

        Map<String, Object> metrics = new HashMap<>();
        metrics.put("readinessScore", progress.getReadinessScore());
        metrics.put("interviewsCompleted", progress.getInterviewsCompleted());
        metrics.put("skillsMastered", progress.getSkillsMastered());
        metrics.put("activeRoadmaps", roadmapCount);
        metrics.put("resumeUploaded", hasResume);
        return ResponseEntity.ok(metrics);
    }
}
