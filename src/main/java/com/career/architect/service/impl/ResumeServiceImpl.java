package com.career.architect.service.impl;

import com.career.architect.entity.Resume;
import com.career.architect.repository.ResumeRepository;
import com.career.architect.repository.UserRepository;
import com.career.architect.service.GeminiClient;
import com.career.architect.service.ResumeAnalysisResponse;
import com.career.architect.service.ResumeService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.parser.AutoDetectParser;
import org.apache.tika.parser.ParseContext;
import org.apache.tika.sax.BodyContentHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class ResumeServiceImpl implements ResumeService {

    private static final Logger logger = LoggerFactory.getLogger(ResumeServiceImpl.class);
    private final GeminiClient geminiClient;
    private final ResumeRepository resumeRepository;
    private final UserRepository userRepository;
    private final com.career.architect.repository.ResumeDataRepository resumeDataRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public ResumeServiceImpl(GeminiClient geminiClient, 
                             ResumeRepository resumeRepository, 
                             UserRepository userRepository,
                             com.career.architect.repository.ResumeDataRepository resumeDataRepository) {
        this.geminiClient = geminiClient;
        this.resumeRepository = resumeRepository;
        this.userRepository = userRepository;
        this.resumeDataRepository = resumeDataRepository;
    }

    @Override
    public ResumeAnalysisResponse analyzeResume(byte[] fileBytes, Long userId) {
        String text = extractText(fileBytes);
        return analyzeResume(text, userId);
    }

    @Override
    public ResumeAnalysisResponse analyzeResume(String resumeText, Long userId) {
        if (resumeText == null || resumeText.isBlank()) {
            return createFallbackResponse("No resume content provided.");
        }

        String prompt = buildRecruiterPrompt(resumeText);
        Optional<String> aiResponse = geminiClient.generateText(prompt);

        ResumeAnalysisResponse response = aiResponse.map(this::parseAIResponse)
                .orElseGet(() -> createFallbackResponse("AI Analysis failed. Please try again later."));

        // Professional Standard: Auto-save structured data to Postgres
        saveResumeData(resumeText, response, userId);
        
        return response;
    }

    private void saveResumeData(String resumeText, ResumeAnalysisResponse response, Long userId) {
        try {
            // 1. Save to resumes table
            Resume resume = new Resume();
            resume.setUserId(userId);
            resume.setResumeText(resumeText);
            resume.setRole(response.getRole());
            resume.setTopSkills(String.join(", ", response.getTopSkills()));
            resume.setMissingSkills(String.join(", ", response.getMissingSkills()));
            resumeRepository.save(resume);

            // 2. Save to resume_data (PostgreSQL Table)
            com.career.architect.entity.ResumeData rData = new com.career.architect.entity.ResumeData();
            rData.setFullName(response.getFullName());
            rData.setCgpa(response.getCgpa());
            rData.setSkills(response.getTopSkills());
            rData.setProjectSummary(response.getProjectSummary());
            resumeDataRepository.save(rData);

            // 3. Sync with user profile for RAG context
            if (userId != null) {
                userRepository.findById(userId).ifPresent(user -> {
                    user.setResumeText(resumeText);
                    userRepository.save(user);
                    logger.info("Synced RAG context for user: {}", userId);
                });
            }
        } catch (Exception e) {
            logger.error("Failed to persist resume data for user: " + userId, e);
        }
    }

    private String extractText(byte[] fileBytes) {
        try {
            AutoDetectParser parser = new AutoDetectParser();
            BodyContentHandler handler = new BodyContentHandler(-1);
            Metadata metadata = new Metadata();
            parser.parse(new ByteArrayInputStream(fileBytes), handler, metadata, new ParseContext());
            return handler.toString();
        } catch (Exception e) {
            logger.error("Failed to extract text from PDF using Tika", e);
            return "";
        }
    }

    private String buildRecruiterPrompt(String resumeText) {
        return "You are a Lead Technical Recruiter. Analyze the following resume text thoroughly.\n\n" +
                "Resume Text:\n" + resumeText + "\n\n" +
                "Return the analysis in STRICT JSON format with the following keys:\n" +
                "- 'fullName': Candidate's full name if found.\n" +
                "- 'cgpa': Candidate's CGPA as a number (e.g. 8.5) or 0.0 if not found.\n" +
                "- 'topSkills': A list of the candidate's strongest technical skills.\n" +
                "- 'projectSummary': A 2-sentence summary of their most significant project.\n" +
                "- 'suggestions': 3 actionable resume improvement tips.\n" +
                "- 'missingSkills': 5 keywords missing for their role.\n" +
                "- 'role': Best professional title (e.g. 'Java Developer').\n\n" +
                "Constraint: Return ONLY the JSON block. Do not include markdown labels.";
    }

    private ResumeAnalysisResponse parseAIResponse(String rawResponse) {
        try {
            // Clean response if AI included markdown
            String cleaned = rawResponse.replaceAll("```json|```", "").trim();
            Map<String, Object> map = objectMapper.readValue(cleaned, new TypeReference<>() {});

            ResumeAnalysisResponse response = new ResumeAnalysisResponse();
            response.setFullName((String) map.getOrDefault("fullName", "Candidate"));
            response.setCgpa(Double.valueOf(String.valueOf(map.getOrDefault("cgpa", 0.0))));
            response.setProjectSummary((String) map.getOrDefault("projectSummary", "No projects found."));
            response.setTopSkills(castToList(map.get("topSkills")));
            response.setSuggestions(castToList(map.get("suggestions")));
            response.setMissingSkills(castToList(map.get("missingSkills")));
            response.setRole((String) map.getOrDefault("role", "Software Engineer"));
            return response;
        } catch (Exception e) {
            logger.error("Failed to parse Gemini response: " + rawResponse, e);
            return createFallbackResponse("Failed to parse analysis results.");
        }
    }

    @SuppressWarnings("unchecked")
    private List<String> castToList(Object obj) {
        if (obj instanceof List<?>) {
            return (List<String>) obj;
        }
        return Collections.emptyList();
    }

    private ResumeAnalysisResponse createFallbackResponse(String error) {
        ResumeAnalysisResponse response = new ResumeAnalysisResponse();
        response.setTopSkills(Collections.singletonList("Analysis unavailable"));
        response.setSuggestions(Collections.singletonList(error));
        response.setMissingSkills(Collections.emptyList());
        response.setRole("Unknown");
        return response;
    }
}
