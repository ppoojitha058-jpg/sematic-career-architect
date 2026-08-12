package com.career.architect.controller;

import com.career.architect.entity.Interview;
import com.career.architect.security.AuthContext;
import com.career.architect.service.InterviewResponse;
import com.career.architect.service.InterviewerService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class InterviewController {

    private final InterviewerService interviewerService;
    private final AuthContext authContext;

    public InterviewController(InterviewerService interviewerService, AuthContext authContext) {
        this.interviewerService = interviewerService;
        this.authContext = authContext;
    }

    @GetMapping("/interviews")
    public ResponseEntity<List<Interview>> getInterviews() {
        Long userId = authContext.getCurrentUserId();
        if (userId == null) userId = 1L;
        return ResponseEntity.ok(interviewerService.getInterviews(userId));
    }

    @PostMapping(value = "/interview", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Object> interview(@RequestBody InterviewRequest request) {
        String sessionId = request.getSessionId() == null || request.getSessionId().isBlank() ? "default-session" : request.getSessionId();
        String message = request.getMessage() == null ? "" : request.getMessage().trim();

        if (message.isBlank()) {
            InterviewResponse response = interviewerService.startInterview(sessionId);
            return ResponseEntity.ok(response);
        }
        return ResponseEntity.ok(interviewerService.answerQuestion(sessionId, message));
    }

    public static class InterviewRequest {
        private String sessionId;
        private String message;

        public String getSessionId() {
            return sessionId;
        }

        public void setSessionId(String sessionId) {
            this.sessionId = sessionId;
        }

        public String getMessage() {
            return message;
        }

        public void setMessage(String message) {
            this.message = message;
        }
    }
}
