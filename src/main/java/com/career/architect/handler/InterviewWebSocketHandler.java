package com.career.architect.handler;

import com.career.architect.service.InterviewResponse;
import com.career.architect.service.InterviewerService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.util.Map;

@Component
public class InterviewWebSocketHandler extends TextWebSocketHandler {

    private final InterviewerService interviewerService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public InterviewWebSocketHandler(InterviewerService interviewerService) {
        this.interviewerService = interviewerService;
    }

    @Override
    protected void handleTextMessage(@NonNull WebSocketSession session, @NonNull TextMessage message) throws Exception {
        String payload = message.getPayload();
        Map<String, String> data = objectMapper.readValue(payload, new com.fasterxml.jackson.core.type.TypeReference<>() {});
        
        String type = data.getOrDefault("type", "");
        String content = data.getOrDefault("content", "");
        String sessionId = session.getId();

        if ("START".equalsIgnoreCase(type)) {
            InterviewResponse response = interviewerService.startInterview(sessionId);
            session.sendMessage(new TextMessage(java.util.Objects.requireNonNull(objectMapper.writeValueAsString(response))));
        } else if ("MESSAGE".equalsIgnoreCase(type)) {
            InterviewResponse response = interviewerService.answerQuestion(sessionId, content);
            session.sendMessage(new TextMessage(java.util.Objects.requireNonNull(objectMapper.writeValueAsString(response))));
        }
    }
}
