package com.career.architect.controller;

import com.career.architect.entity.Resume;
import com.career.architect.repository.ResumeRepository;
import com.career.architect.security.AuthContext;
import com.career.architect.service.JobResponse;
import com.career.architect.service.JobSearchService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;

@RestController
@RequestMapping("/api/jobs")
public class JobController {

    private static final List<String> DEFAULT_SKILLS = Arrays.asList(
            "Java", "Spring Boot", "React", "Python", "SQL",
            "JavaScript", "Node.js", "AWS", "Docker", "Machine Learning"
    );

    private final JobSearchService jobSearchService;
    private final ResumeRepository resumeRepository;
    private final AuthContext authContext;

    public JobController(JobSearchService jobSearchService,
                         ResumeRepository resumeRepository,
                         AuthContext authContext) {
        this.jobSearchService = jobSearchService;
        this.resumeRepository = resumeRepository;
        this.authContext = authContext;
    }

    @GetMapping("/recommendations")
    public ResponseEntity<List<JobResponse>> getJobRecommendations(
            @RequestParam(defaultValue = "India") String location) {

        Long userId = authContext.getCurrentUserId();

        // Try to get skills from user's latest resume
        List<String> skills = null;
        if (userId != null) {
            skills = resumeRepository.findTopByUserIdOrderByUpdatedAtDesc(userId)
                    .filter(r -> r.getTopSkills() != null && !r.getTopSkills().isBlank())
                    .map(Resume::getTopSkills)
                    .map(s -> Arrays.asList(s.split(",\\s*")))
                    .orElse(null);
        }

        // Fall back to default IT skills for India market
        if (skills == null || skills.isEmpty()) {
            skills = DEFAULT_SKILLS;
        }

        List<JobResponse> jobs = jobSearchService.findJobs(skills, location);
        return ResponseEntity.ok(jobs);
    }
}
