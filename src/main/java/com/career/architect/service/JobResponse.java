package com.career.architect.service;

import java.util.List;

public class JobResponse {
    private String title;
    private String company;
    private String location;
    private String description;
    private String redirectUrl;
    private int matchScore;
    private List<String> missingSkills;

    public JobResponse() {}

    public JobResponse(String title, String company, String location, String description, String redirectUrl, int matchScore, List<String> missingSkills) {
        this.title = title;
        this.company = company;
        this.location = location;
        this.description = description;
        this.redirectUrl = redirectUrl;
        this.matchScore = matchScore;
        this.missingSkills = missingSkills;
    }

    // Getters and Setters
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getCompany() { return company; }
    public void setCompany(String company) { this.company = company; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getRedirectUrl() { return redirectUrl; }
    public void setRedirectUrl(String redirectUrl) { this.redirectUrl = redirectUrl; }
    public int getMatchScore() { return matchScore; }
    public void setMatchScore(int matchScore) { this.matchScore = matchScore; }
    public List<String> getMissingSkills() { return missingSkills; }
    public void setMissingSkills(List<String> missingSkills) { this.missingSkills = missingSkills; }
}
