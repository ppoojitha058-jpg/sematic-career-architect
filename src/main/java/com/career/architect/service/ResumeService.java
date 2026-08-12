package com.career.architect.service;

public interface ResumeService {
    ResumeAnalysisResponse analyzeResume(String resumeText, Long userId);
    ResumeAnalysisResponse analyzeResume(byte[] fileBytes, Long userId);
}
