package com.career.architect.service;

import com.career.architect.entity.Interview;
import java.util.List;

public interface InterviewerService {
    InterviewResponse chat(String sessionId, String resumeContext, String message);
    InterviewResponse startInterview(String sessionId);
    InterviewResponse answerQuestion(String sessionId, String answer);
    List<Interview> getInterviews(Long userId);
}
