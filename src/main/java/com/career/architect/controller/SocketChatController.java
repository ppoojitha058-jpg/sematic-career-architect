package com.career.architect.controller;

import com.career.architect.entity.User;
import com.career.architect.repository.UserRepository;
import com.career.architect.security.AuthContext;
import com.career.architect.service.InterviewResponse;
import com.career.architect.service.InterviewerService;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.SendTo;
import org.springframework.stereotype.Controller;

@Controller
public class SocketChatController {

    private final InterviewerService interviewerService;
    private final UserRepository userRepository;
    private final AuthContext authContext;

    public SocketChatController(InterviewerService interviewerService, UserRepository userRepository, AuthContext authContext) {
        this.interviewerService = interviewerService;
        this.userRepository = userRepository;
        this.authContext = authContext;
    }

    @MessageMapping("/chat")
    @SendTo("/topic/interview")
    public SocketChatResponse chat(SocketChatRequest request) {
        Long userId = authContext.getCurrentUserId();
        if (userId == null) userId = 1L;

        String sessionId = "user_" + userId + "_interview_session";
        User user = userRepository.findById(userId).orElse(null);
        String resumeContext = (user != null && user.getResumeText() != null)
                ? user.getResumeText()
                : "No resume provided.";

        InterviewResponse interviewResponse = interviewerService.chat(sessionId, resumeContext, request.getMessage());

        SocketChatResponse response = new SocketChatResponse();
        response.setRole("ai");
        response.setContent(interviewResponse.getAiReply());
        response.setTechnicalScore(interviewResponse.getTechnicalScore());
        response.setCommunicationScore(interviewResponse.getCommunicationScore());
        response.setProblemSolvingScore(interviewResponse.getProblemSolvingScore());
        response.setOverallScore(interviewResponse.getOverallScore());
        return response;
    }

    public static class SocketChatRequest {
        private String message;

        public String getMessage() {
            return message;
        }

        public void setMessage(String message) {
            this.message = message;
        }
    }

    public static class SocketChatResponse {
        private String role;
        private String content;
        private int technicalScore;
        private int communicationScore;
        private int problemSolvingScore;
        private double overallScore;

        public String getRole() {
            return role;
        }

        public void setRole(String role) {
            this.role = role;
        }

        public String getContent() {
            return content;
        }

        public void setContent(String content) {
            this.content = content;
        }

        public int getTechnicalScore() {
            return technicalScore;
        }

        public void setTechnicalScore(int technicalScore) {
            this.technicalScore = technicalScore;
        }

        public int getCommunicationScore() {
            return communicationScore;
        }

        public void setCommunicationScore(int communicationScore) {
            this.communicationScore = communicationScore;
        }

        public int getProblemSolvingScore() {
            return problemSolvingScore;
        }

        public void setProblemSolvingScore(int problemSolvingScore) {
            this.problemSolvingScore = problemSolvingScore;
        }

        public double getOverallScore() {
            return overallScore;
        }

        public void setOverallScore(double overallScore) {
            this.overallScore = overallScore;
        }
    }
}
