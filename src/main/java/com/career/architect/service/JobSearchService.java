package com.career.architect.service;

import java.util.List;

public interface JobSearchService {
    List<JobResponse> findJobs(List<String> skills, String location);
}
