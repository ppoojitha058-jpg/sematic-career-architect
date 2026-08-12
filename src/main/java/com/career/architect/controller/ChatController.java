package com.career.architect.controller;

import com.career.architect.entity.User;
import com.career.architect.repository.UserRepository;
import com.career.architect.security.AuthContext;
import com.career.architect.service.InterviewResponse;
import com.career.architect.service.InterviewerService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class ChatController {

    private final InterviewerService interviewerService;
    private final UserRepository userRepository;
    private final AuthContext authContext;

    public ChatController(InterviewerService interviewerService, UserRepository userRepository, AuthContext authContext) {
        this.interviewerService = interviewerService;
        this.userRepository = userRepository;
        this.authContext = authContext;
    }

    @PostMapping("/chat")
    public InterviewResponse chat(@RequestBody ChatRequest request) {
        Long userId = authContext.getCurrentUserId();
        if (userId == null) userId = 1L;

        String sessionId = "user_" + userId + "_interview_session";
        User user = userRepository.findById(userId).orElse(null);
        String resumeContext = (user != null && user.getResumeText() != null)
                ? user.getResumeText()
                : "No resume provided.";
        return interviewerService.chat(sessionId, resumeContext, request.getMessage());
    }

    public static class ChatRequest {
        private String message;

        public String getMessage() {
            return message;
        }

        public void setMessage(String message) {
            this.message = message;
        }
    }
}
