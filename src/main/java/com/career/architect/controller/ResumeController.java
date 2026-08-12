package com.career.architect.controller;

import com.career.architect.entity.Resume;
import com.career.architect.repository.ResumeRepository;
import com.career.architect.security.AuthContext;
import com.career.architect.service.ResumeAnalysisResponse;
import com.career.architect.service.ResumeService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/resume")
public class ResumeController {

    private final ResumeService resumeService;
    private final ResumeRepository resumeRepository;
    private final AuthContext authContext;

    public ResumeController(ResumeService resumeService, ResumeRepository resumeRepository, AuthContext authContext) {
        this.resumeService = resumeService;
        this.resumeRepository = resumeRepository;
        this.authContext = authContext;
    }

    @PostMapping("/upload")
    public ResponseEntity<ResumeAnalysisResponse> uploadResume(@RequestParam("file") MultipartFile file) {
        try {
            byte[] bytes = file.getBytes();
            Long userId = authContext.getCurrentUserId();
            if (userId == null) userId = 1L; // fallback for migration

            ResumeAnalysisResponse response = resumeService.analyzeResume(bytes, userId);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @GetMapping("/latest")
    public ResponseEntity<ResumeStatus> latestResume() {
        boolean exists = resumeRepository.findTopByOrderByUpdatedAtDesc().isPresent();
        return ResponseEntity.ok(new ResumeStatus(exists));
    }

    @GetMapping("/data")
    public ResponseEntity<Resume> getLatestResumeData() {
        return resumeRepository.findTopByOrderByUpdatedAtDesc()
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    public static class ResumeStatus {
        private boolean exists;

        public ResumeStatus(boolean exists) {
            this.exists = exists;
        }

        public boolean isExists() {
            return exists;
        }

        public void setExists(boolean exists) {
            this.exists = exists;
        }
    }
}
