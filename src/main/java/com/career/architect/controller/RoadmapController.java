package com.career.architect.controller;

import com.career.architect.service.RoadmapResponse;
import com.career.architect.service.RoadmapService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/roadmap")
public class RoadmapController {

    private final RoadmapService roadmapService;

    public RoadmapController(RoadmapService roadmapService) {
        this.roadmapService = roadmapService;
    }

    @PostMapping("/generate")
    public ResponseEntity<RoadmapResponse> generateRoadmap(@RequestBody RoadmapRequest request) {
        RoadmapResponse response = roadmapService.generateRoadmap(request.getSkill());
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{skill}")
    public ResponseEntity<RoadmapResponse> getRoadmap(@PathVariable String skill) {
        RoadmapResponse response = roadmapService.generateRoadmap(skill);
        return ResponseEntity.ok(response);
    }

    public static class RoadmapRequest {
        private String skill;
        public String getSkill() { return skill; }
        public void setSkill(String skill) { this.skill = skill; }
    }
}
