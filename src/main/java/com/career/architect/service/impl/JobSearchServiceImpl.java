package com.career.architect.service.impl;

import com.career.architect.service.JobResponse;
import com.career.architect.service.JobSearchService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.*;
import java.util.stream.Collectors;

@Service
@SuppressWarnings("unchecked")
public class JobSearchServiceImpl implements JobSearchService {

    private static final Logger log = LoggerFactory.getLogger(JobSearchServiceImpl.class);

    @Value("${adzuna.app.id:aa3fa5c2}")
    private String appId;

    @Value("${adzuna.app.key:d0c19a512dd0c46cea0f4c5209b52f65}")
    private String appKey;

    private final RestTemplate restTemplate = new RestTemplate();

    @Override
    public List<JobResponse> findJobs(List<String> userSkills, String location) {
        log.info("Finding jobs for skills: {} in location: {}", userSkills, location);
        if (userSkills == null || userSkills.isEmpty()) {
            return Collections.emptyList();
        }

        String country = resolveCountryCode(location);

        // Search using top 3 skills individually, then combine results
        List<String> searchSkills = userSkills.stream().limit(3).collect(Collectors.toList());
        Map<String, Map<String, Object>> allJobs = new LinkedHashMap<>();

        for (String skill : searchSkills) {
            try {
                List<Map<String, Object>> results = searchAdzuna(skill, country, 10);
                log.info("Skill '{}' returned {} results", skill, results.size());
                for (Map<String, Object> job : results) {
                    String id = Objects.toString(job.get("id"), "");
                    if (!id.isEmpty() && !allJobs.containsKey(id)) {
                        allJobs.put(id, job);
                    }
                }
            } catch (Exception e) {
                log.warn("Error searching for skill '{}': {}", skill, e.getMessage());
            }
        }

        log.info("Total unique jobs collected: {}", allJobs.size());

        if (allJobs.isEmpty()) {
            return Collections.emptyList();
        }

        return allJobs.values().stream().map(job -> {
            String title = Objects.toString(job.get("title"), "Job Opening");

            String company = "Unknown Company";
            Object companyObj = job.get("company");
            if (companyObj instanceof Map<?, ?> companyMap) {
                company = Objects.toString(companyMap.get("display_name"), "Unknown Company");
            }

            String jobLoc = location != null ? location : "India";
            Object locObj = job.get("location");
            if (locObj instanceof Map<?, ?> locMap) {
                jobLoc = Objects.toString(locMap.get("display_name"), jobLoc);
            }

            String desc = Objects.toString(job.get("description"), "");
            String redirectUrl = Objects.toString(job.get("redirect_url"), "#");
            int score = calculateMatchScore(userSkills, desc + " " + title);
            List<String> missing = findMissingSkills(userSkills, desc + " " + title);

            return new JobResponse(title, company, jobLoc, desc, redirectUrl, score, missing);
        }).sorted(Comparator.comparingInt(JobResponse::getMatchScore).reversed())
          .limit(15)
          .collect(Collectors.toList());
    }

    private List<Map<String, Object>> searchAdzuna(String query, String country, int maxResults) {
        String url = UriComponentsBuilder
                .fromHttpUrl("https://api.adzuna.com/v1/api/jobs/" + country + "/search/1")
                .queryParam("app_id", appId)
                .queryParam("app_key", appKey)
                .queryParam("what", query)
                .queryParam("results_per_page", maxResults)
                .queryParam("content-type", "application/json")
                .build()
                .toUriString();

        Map<String, Object> response = (Map<String, Object>) restTemplate.getForObject(url, Map.class);
        if (response == null || !response.containsKey("results")) {
            return Collections.emptyList();
        }

        Object resultsObj = response.get("results");
        if (!(resultsObj instanceof List<?>)) {
            return Collections.emptyList();
        }

        return ((List<?>) resultsObj).stream()
                .filter(Map.class::isInstance)
                .map(obj -> (Map<String, Object>) obj)
                .collect(Collectors.toList());
    }

    private String resolveCountryCode(String location) {
        if (location == null) return "in";
        return switch (location.toLowerCase()) {
            case "india", "bengaluru", "bangalore", "hyderabad", "mumbai", "pune", "delhi", "chennai" -> "in";
            case "uk", "united kingdom", "london" -> "gb";
            case "us", "usa", "united states" -> "us";
            case "australia", "sydney", "melbourne" -> "au";
            case "canada", "toronto" -> "ca";
            case "germany", "berlin" -> "de";
            default -> "in";
        };
    }

    private int calculateMatchScore(List<String> userSkills, String jobText) {
        if (userSkills.isEmpty()) return 0;
        String lowerText = jobText.toLowerCase();
        long matches = userSkills.stream()
                .filter(skill -> lowerText.contains(skill.toLowerCase()))
                .count();
        return (int) ((matches * 100) / userSkills.size());
    }

    private List<String> findMissingSkills(List<String> userSkills, String jobText) {
        String lowerText = jobText.toLowerCase();
        return userSkills.stream()
                .filter(skill -> !lowerText.contains(skill.toLowerCase()))
                .limit(3)
                .collect(Collectors.toList());
    }
}
