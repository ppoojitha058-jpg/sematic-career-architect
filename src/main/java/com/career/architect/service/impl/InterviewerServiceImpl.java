package com.career.architect.service.impl;

import com.career.architect.entity.Interview;
import com.career.architect.entity.InterviewMessage;
import com.career.architect.repository.InterviewRepository;
import com.career.architect.repository.ResumeRepository;
import com.career.architect.repository.UserRepository;
import com.career.architect.security.AuthContext;
import com.career.architect.service.GeminiClient;
import com.career.architect.service.InterviewResponse;
import com.career.architect.service.InterviewerService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.time.LocalDateTime;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class InterviewerServiceImpl implements InterviewerService {

    private static final Logger logger = LoggerFactory.getLogger(InterviewerServiceImpl.class);
    private final GeminiClient geminiClient;
    private final ResumeRepository resumeRepository;
    private final InterviewRepository interviewRepository;
    private final UserRepository userRepository;
    private final AuthContext authContext;
    private final Map<String, InterviewSession> sessions = new LinkedHashMap<>();
    private final ObjectMapper objectMapper = new ObjectMapper();

    public InterviewerServiceImpl(GeminiClient geminiClient, ResumeRepository resumeRepository, InterviewRepository interviewRepository, UserRepository userRepository, AuthContext authContext) {
        this.geminiClient = geminiClient;
        this.resumeRepository = resumeRepository;
        this.interviewRepository = interviewRepository;
        this.userRepository = userRepository;
        this.authContext = authContext;
    }

    @Override
    public InterviewResponse chat(String sessionId, String resumeContext, String message) {
        if (sessionId == null || sessionId.isBlank()) {
            sessionId = "default-session";
        }

        InterviewSession session = sessions.computeIfAbsent(sessionId, id -> createSession(resumeContext));
        String cleanedMessage = message == null ? "" : message.trim();

        if (!session.isStarted()) {
            session.setStarted(true);
            String opening = "Let's begin your interview practice. " + session.getIntro();
            String currentQuestion = session.getCurrentQuestion();
            String reply = askGeminiForQuestion(resumeContext, currentQuestion)
                    .orElse(opening + "\n\n" + currentQuestion);
            return buildResponse(reply, 0, 0, 0);
        }

        if (cleanedMessage.isBlank()) {
            return buildResponse("Please answer the current question so I can evaluate your response.", 0, 0, 0);
        }

        String currentQuestion = session.getCurrentQuestion();
        int technical = evaluateTechnical(cleanedMessage, session.getTopics());
        int communication = evaluateCommunication(cleanedMessage);
        int problemSolving = evaluateProblemSolving(cleanedMessage);
        String feedback = String.format("I would rate your answer: Technical %d/10, Communication %d/10, Problem Solving %d/10. ", technical, communication, problemSolving);
        String nextQuestion = session.getNextQuestion();
        session.advance();

        String result = askGeminiForFeedback(resumeContext, currentQuestion, cleanedMessage, nextQuestion)
                .orElse(feedback + (nextQuestion != null ? nextQuestion : "That's our last question for this session. Great work practicing your interview skills!"));
        return buildResponse(result, technical, communication, problemSolving);
    }

    @Override
    public InterviewResponse startInterview(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            sessionId = "default-session";
        }
        String resumeText = fetchLatestResumeText();
        Long userId = authContext.getCurrentUserId();
        if (userId == null) userId = 1L;
        String profile = fetchUserProfile(userId);
        InterviewSession session = sessions.computeIfAbsent(sessionId, id -> createSession(resumeText));
        session.setStarted(true);
        String prompt = buildHumanRecruiterPrompt(resumeText, profile);
        String question = geminiClient.generateText(prompt)
                .orElse(getFallbackStartupQuestion(resumeText));
        session.setLastQuestion(question);

        // Save to MongoDB
        Interview interview = new Interview();
        interview.setUserId(userId);
        interview.setTitle("AI Technical Interview - " + LocalDateTime.now().toString());
        interview.getMessages().add(new InterviewMessage("ai", question));
        interview = interviewRepository.save(interview);
        session.setInterviewId(interview.getId());

        InterviewResponse response = new InterviewResponse();
        response.setAiReply(question);
        response.setTechnicalScore(0);
        response.setCommunicationScore(0);
        response.setProblemSolvingScore(0);
        response.setOverallScore(0.0);
        return response;
    }

    @Override
    public InterviewResponse answerQuestion(String sessionId, String answer) {
        final String effectiveSessionId = (sessionId == null || sessionId.isBlank()) ? "default-session" : sessionId;
        final String effectiveAnswer = (answer == null) ? "" : answer;

        if (isDone(effectiveAnswer)) {
            logger.info("Session {} requested termination.", effectiveSessionId);
            sessions.remove(effectiveSessionId);
            // ...
            InterviewResponse doneResponse = new InterviewResponse();
            doneResponse.setAiReply("Thank you for practicing. The interview is finished.");
            doneResponse.setTechnicalScore(0);
            doneResponse.setCommunicationScore(0);
            doneResponse.setProblemSolvingScore(0);
            doneResponse.setOverallScore(0.0);
            return doneResponse;
        }

        InterviewSession session = sessions.get(effectiveSessionId);
        if (session == null) {
             session = createSession(fetchLatestResumeText());
             sessions.put(effectiveSessionId, session);
        }
        
        final InterviewSession effectiveSession = session;
        String resumeText = effectiveSession.getResumeText();
        Long userId = authContext.getCurrentUserId();
        if (userId == null) userId = 1L;
        String profile = fetchUserProfile(userId);
        logger.info("Processing answer for session {}: '{}'", effectiveSessionId, effectiveAnswer);
        
        String interviewId = effectiveSession.getInterviewId();
        StringBuilder historyBuilder = new StringBuilder();
        
        if (interviewId != null) {
            Interview interview = interviewRepository.findById(java.util.Objects.requireNonNull(interviewId)).orElse(null);
            if (interview != null) {
                // 1. Add current user message to history
                interview.getMessages().add(new InterviewMessage("user", effectiveAnswer));
                
                // 2. Format history for AI
                for (InterviewMessage msg : interview.getMessages()) {
                    String roleLabel = msg.getRole().equalsIgnoreCase("user") ? "User" : "AI";
                    historyBuilder.append(roleLabel).append(": \"").append(msg.getContent()).append("\"\n");
                }
                
                // 3. Generate AI Response with FULL History and Scoring
                String historyPrompt = buildFollowUpPromptWithHistory(resumeText, profile, historyBuilder.toString());
                String aiRawResponse = geminiClient.generateText(historyPrompt).orElse("");
                
                String reply = "I am having trouble processing that. Could you repeat?";
                int tech = 0, comm = 0, prob = 0;

                try {
                    String cleaned = aiRawResponse;
                    int jsonStart = cleaned.indexOf('{');
                    int jsonEnd = cleaned.lastIndexOf('}');
                    if (jsonStart >= 0 && jsonEnd > jsonStart) {
                        cleaned = cleaned.substring(jsonStart, jsonEnd + 1);
                    }
                    JsonNode node = objectMapper.readTree(cleaned);
                    if (node.has("reply")) reply = node.get("reply").asText();
                    if (node.has("technical")) tech = node.get("technical").asInt();
                    if (node.has("communication")) comm = node.get("communication").asInt();
                    if (node.has("problemSolving")) prob = node.get("problemSolving").asInt();
                } catch (Exception e) {
                    logger.warn("Failed to parse AI JSON response, falling back to text. Raw: {}", aiRawResponse);
                    reply = aiRawResponse.isBlank() ? getFallbackFollowUpQuestion(resumeText) : aiRawResponse;
                }

                effectiveSession.setLastQuestion(reply);
                interview.getMessages().add(new InterviewMessage("ai", reply));
                
                interview.setTechnicalScore((double) tech);
                interview.setCommunicationScore((double) comm);
                interview.setProblemSolvingScore((double) prob);
                interview.setOverallScore((tech + comm + prob) / 3.0);
                
                interviewRepository.save(interview);
                return buildResponse(reply, tech, comm, prob);
            }
        }

        // Fallback for sessions without DB persistence (Safety net)
        String previousQuestion = effectiveSession.getLastQuestion();
        String followUpPrompt = buildFollowUpPrompt(resumeText, previousQuestion, effectiveAnswer);
        String finalNextQuestion = geminiClient.generateText(followUpPrompt)
                .orElse(getFallbackFollowUpQuestion(resumeText));
        effectiveSession.setLastQuestion(finalNextQuestion);
        return buildResponse(finalNextQuestion, evaluateTechnical(effectiveAnswer, effectiveSession.getTopics()), evaluateCommunication(effectiveAnswer), evaluateProblemSolving(effectiveAnswer));
    }

    @Override
    public List<Interview> getInterviews(Long userId) {
        return interviewRepository.findByUserIdOrderByDateTakenDesc(userId);
    }

    private String fetchLatestResumeText() {
        return resumeRepository.findTopByOrderByUpdatedAtDesc()
                .map(resume -> resume.getResumeText())
                .filter(text -> text != null && !text.isBlank())
                .orElse("A candidate with an Information Science background experienced in data systems, information retrieval, analytics, and software engineering.");
    }

    private String fetchUserProfile(long userId) {
        return userRepository.findById(userId)
                .map(u -> String.format("Title: %s\nBio: %s\nSkills: %s\nExperience: %s\nTarget Role: %s",
                        u.getTitle() != null ? u.getTitle() : "",
                        u.getBio()   != null ? u.getBio()   : "",
                        u.getSkills()          != null ? u.getSkills()          : "",
                        u.getExperienceLevel() != null ? u.getExperienceLevel() : "",
                        u.getTargetRole()      != null ? u.getTargetRole()      : ""))
                .orElse("No profile details provided.");
    }

    private String buildHumanRecruiterPrompt(String resumeText, String profile) {
        return "You are an expert Senior Technical Interviewer at Google. Your goal is to conduct a natural, high-stakes conversation.\n\n" +
                "CANDIDATE CONTEXT (RAG):\n" +
                "PROFILE:\n" + profile + "\n" +
                "RESUME:\n" + resumeText + "\n\n" +
                "INSTRUCTIONS:\n" +
                "1. ACTIVE LISTENING: Your first response must be a warm, professional greeting and an invitation to introduce themselves.\n" +
                "2. HUMAN TONE: Keep responses short (2-3 sentences). Use natural bridge phrases. No bullet points.\n" +
                "3. CONTEXTUAL: Use the profile and resume to ask targeted questions later. For now, start the session.\n" +
                "4. RETURN FORMAT: Return ONLY your spoken words.";
    }

    private String buildFollowUpPrompt(String resumeText, String previousQuestion, String answer) {
        return "You are an expert Senior Technical Interviewer. You are a professional listening to a candidate. Maintain a natural, conversational flow.\n\n" +
                "RESUME CONTEXT:\n" + resumeText + "\n\n" +
                "PREVIOUS QUESTION:\n" + previousQuestion + "\n\n" +
                "CANDIDATE ANSWER:\n" + answer + "\n\n" +
                "1. ACTIVE LISTENING:\n" +
                "Acknowledge the candidate's answer directly before moving on. Validate their effort.\n\n" +
                "2. DYNAMIC FLOW:\n" +
                "Ask a relevant follow-up question based on their answer or the resume. Do not ask more than one question at a time.\n\n" +
                "3. HUMAN TONE & VOICE OPTIMIZATION:\n" +
                "Keep responses short (max 2-3 sentences). Use natural bridge phrases. No bullet points.\n\n" +
                "4. NO REPETITION:\n" +
                "Do not repeat previous questions. Move deeper into technical details. Return ONLY the interviewer's speech.";
    }

    private String buildFollowUpPromptWithHistory(String resumeText, String profile, String history) {
        return "You are an expert Senior Technical Interviewer at Google. You are an ELITE active listener.\n\n" +
                "CANDIDATE CONTEXT (RAG):\n" +
                "PROFILE:\n" + profile + "\n" +
                "RESUME:\n" + resumeText + "\n\n" +
                "CONVERSATION HISTORY:\n" + history + "\n" +
                "CRITICAL INSTRUCTIONS:\n" +
                "1. ANALYZE & RESPOND: If the user answered a question, provide a thoughtful technical acknowledgment or critique. If the user asked a question (e.g., 'What does my resume say about X?'), answer it accurately using the RAG context.\n" +
                "2. HUMAN FLOW: Maintain a back-and-forth dialogue. Do not repeat questions. Move deeper into technical details based on the Resume and Profile.\n" +
                "3. CONCISE: Keep responses to 2-3 natural sentences. No bullet points.\n" +
                "4. SCORING: Evaluate the User's LAST message for Technical, Communication, and Problem Solving skills (1-10).\n\n" +
                "RETURN FORMAT (JSON):\n" +
                "{\n" +
                "  \"reply\": \"Your spoken words here\",\n" +
                "  \"technical\": 8,\n" +
                "  \"communication\": 9,\n" +
                "  \"problemSolving\": 7\n" +
                "}";
    }

    private String getFallbackStartupQuestion(String resumeText) {
        return "I apologize, but I am currently experiencing network delays and my connection to the AI is limited. Let's start with a general question: Could you tell me a little bit about your professional background?";
    }

    private String getFallbackFollowUpQuestion(String resumeText) {
        return "I am experiencing a brief network delay and didn't catch all of that. Could you please repeat or elaborate on what you were just saying?";
    }

    private boolean isDone(String text) {
        if (text == null) {
            return false;
        }
        String normalized = text.trim().toLowerCase(Locale.ROOT);
        return normalized.contains("i am done") || normalized.contains("i'm done") || normalized.contains("i am finished") || normalized.contains("i'm finished") || normalized.equals("done") || normalized.equals("finished");
    }

    private Optional<String> askGeminiForQuestion(String resumeContext, String question) {
        if (question == null) {
            return Optional.empty();
        }
        String prompt = "You are an interview coach. Use the resume context to ask the following interview question in a concise way:\n\n"
                + "Resume context:\n" + resumeContext + "\n\n"
                + "Question:\n" + question + "\n\n"
                + "Only return the interview prompt without any extra commentary.";
        return geminiClient.generateText(prompt);
    }

    private Optional<String> askGeminiForFeedback(String resumeContext, String question, String answer, String nextQuestion) {
        String prompt = "You are an interview coach providing feedback on a candidate response.\n\n"
                + "Resume context:\n" + resumeContext + "\n\n"
                + "Interview question:\n" + question + "\n\n"
                + "Candidate answer:\n" + answer + "\n\n"
                + "Provide a short, constructive evaluation on Technical, Communication, and Problem Solving. "
                + "Then ask the next interview question. "
                + (nextQuestion != null ? "Use this next question: " + nextQuestion : "If there are no more questions, say this is the final coaching remark.");
        return geminiClient.generateText(prompt);
    }

    private InterviewResponse buildResponse(String reply, int technical, int communication, int problemSolving) {
        InterviewResponse response = new InterviewResponse();
        response.setAiReply(reply);
        response.setTechnicalScore(technical);
        response.setCommunicationScore(communication);
        response.setProblemSolvingScore(problemSolving);
        response.setOverallScore((technical + communication + problemSolving) / 3.0);
        return response;
    }

    private InterviewSession createSession(String resumeContext) {
        String normalized = resumeContext == null ? "" : resumeContext.toLowerCase(Locale.ROOT);
        Set<String> topics = extractTopics(normalized);
        List<String> questions = buildQuestions(topics);
        String intro = "I will ask 3 targeted questions based on your resume and experience.";
        if (topics.isEmpty()) {
            intro = "I will ask general technical interview questions to help you practice.";
            questions = buildQuestions(Set.of("software development", "communication", "problem solving"));
        }
        return new InterviewSession(new ArrayList<>(topics), questions, intro, resumeContext);
    }

    private Set<String> extractTopics(String resumeText) {
        Set<String> topics = new TreeSet<>();
        if (resumeText == null || resumeText.isBlank()) {
            return topics;
        }

        List<String> knownTopics = List.of("java", "spring boot", "react", "typescript", "javascript", "python", "sql", "aws", "docker", "kubernetes", "rest api", "microservices", "git", "agile", "machine learning", "data structures", "algorithms");
        for (String topic : knownTopics) {
            if (resumeText.contains(topic)) {
                topics.add(topic.equals("rest api") ? "REST API" : capitalize(topic));
            }
        }

        Pattern projectPattern = Pattern.compile("project[s]?\s*(?:[:\\-])?\s*([A-Za-z0-9 &,-]+)", Pattern.CASE_INSENSITIVE);
        Matcher matcher = projectPattern.matcher(resumeText);
        while (matcher.find()) {
            String projectName = matcher.group(1).trim();
            if (!projectName.isBlank() && projectName.length() < 40) {
                topics.add(capitalize(projectName));
            }
        }

        if (topics.size() > 5) {
            return topics.stream().limit(5).collect(Collectors.toCollection(LinkedHashSet::new));
        }
        return topics;
    }

    private List<String> buildQuestions(Set<String> topics) {
        List<String> questions = new ArrayList<>();
        for (String topic : topics) {
            if (questions.size() >= 3) {
                break;
            }
            questions.add(String.format("Tell me about a time you used %s in a project. What challenge did you face and how did you solve it?", topic));
        }
        while (questions.size() < 3) {
            questions.add("Describe a technical challenge you solved and what you learned from it.");
        }
        return questions;
    }

    private int evaluateTechnical(String answer, List<String> topics) {
        int score = Math.min(10, Math.max(3, answer.split("\\s+").length / 8 + 3));
        for (String topic : topics) {
            if (answer.toLowerCase(Locale.ROOT).contains(topic.toLowerCase(Locale.ROOT))) {
                score = Math.min(10, score + 1);
            }
        }
        return score;
    }

    private int evaluateCommunication(String answer) {
        int length = answer.split("\\s+").length;
        if (length < 10) {
            return 4;
        }
        if (length < 25) {
            return 6;
        }
        return Math.min(10, 6 + length / 15);
    }

    private int evaluateProblemSolving(String answer) {
        String lower = answer.toLowerCase(Locale.ROOT);
        int score = 4;
        if (lower.contains("identify") || lower.contains("troubleshoot") || lower.contains("debug") || lower.contains("optimize")) {
            score += 2;
        }
        if (lower.contains("design") || lower.contains("architecture") || lower.contains("tradeoff")) {
            score += 2;
        }
        return Math.min(10, score);
    }

    private String capitalize(String input) {
        if (input == null || input.isBlank()) {
            return input;
        }
        String[] parts = input.split("[\\s_-]+");
        StringBuilder builder = new StringBuilder();
        for (String part : parts) {
            if (part.isBlank()) {
                continue;
            }
            builder.append(Character.toUpperCase(part.charAt(0)));
            builder.append(part.substring(1));
            builder.append(" ");
        }
        return builder.toString().trim();
    }

    private static class InterviewSession {
        private final List<String> topics;
        private final List<String> questions;
        private final String intro;
        private final String resumeText;
        private String lastQuestion;
        private String interviewId;
        private int questionIndex;
        private boolean started;

        InterviewSession(List<String> topics, List<String> questions, String intro, String resumeText) {
            this.topics = topics;
            this.questions = questions;
            this.intro = intro;
            this.resumeText = resumeText;
            this.questionIndex = 0;
            this.lastQuestion = null;
            this.started = false;
        }

        String getIntro() {
            return intro;
        }

        List<String> getTopics() {
            return topics;
        }

        String getResumeText() {
            return resumeText;
        }

        String getLastQuestion() {
            return lastQuestion;
        }

        void setLastQuestion(String lastQuestion) {
            this.lastQuestion = lastQuestion;
        }

        boolean isStarted() {
            return started;
        }

        void setStarted(boolean started) {
            this.started = started;
        }

        String getCurrentQuestion() {
            if (questionIndex < questions.size()) {
                return questions.get(questionIndex);
            }
            return null;
        }

        String getNextQuestion() {
            if (questionIndex + 1 < questions.size()) {
                return questions.get(questionIndex + 1);
            }
            return null;
        }

        void advance() {
            if (questionIndex < questions.size()) {
                questionIndex++;
            }
        }

        String getInterviewId() {
            return interviewId;
        }

        void setInterviewId(String interviewId) {
            this.interviewId = interviewId;
        }
    }
}
