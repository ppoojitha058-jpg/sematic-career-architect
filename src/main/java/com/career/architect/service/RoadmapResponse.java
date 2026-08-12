package com.career.architect.service;

import java.util.List;

public class RoadmapResponse {
    private String title;
    private String description;
    private List<RoadmapNode> phases;
    private List<RoadmapRecommendation> recommendations;

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public List<RoadmapNode> getPhases() { return phases; }
    public void setPhases(List<RoadmapNode> phases) { this.phases = phases; }
    public List<RoadmapRecommendation> getRecommendations() { return recommendations; }
    public void setRecommendations(List<RoadmapRecommendation> recommendations) { this.recommendations = recommendations; }

    public static class RoadmapNode {
        private String phaseName;
        private List<RoadmapItem> items;

        public String getPhaseName() { return phaseName; }
        public void setPhaseName(String phaseName) { this.phaseName = phaseName; }
        public List<RoadmapItem> getItems() { return items; }
        public void setItems(List<RoadmapItem> items) { this.items = items; }
    }

    public static class RoadmapItem {
        private String title;
        private String recommendation;
        private String why;

        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }
        public String getRecommendation() { return recommendation; }
        public void setRecommendation(String recommendation) { this.recommendation = recommendation; }
        public String getWhy() { return why; }
        public void setWhy(String why) { this.why = why; }
    }

    public static class RoadmapRecommendation {
        private String component;
        private String tool;
        private String purpose;
        private String groupId;
        private String artifactId;

        public String getComponent() { return component; }
        public void setComponent(String component) { this.component = component; }
        public String getTool() { return tool; }
        public void setTool(String tool) { this.tool = tool; }
        public String getPurpose() { return purpose; }
        public void setPurpose(String purpose) { this.purpose = purpose; }
        public String getGroupId() { return groupId; }
        public void setGroupId(String groupId) { this.groupId = groupId; }
        public String getArtifactId() { return artifactId; }
        public void setArtifactId(String artifactId) { this.artifactId = artifactId; }
    }

    private List<RoadmapGraphPhase> roadmap;
    private List<RoadmapGraphEdge> edges;

    public List<RoadmapGraphPhase> getRoadmap() { return roadmap; }
    public void setRoadmap(List<RoadmapGraphPhase> roadmap) { this.roadmap = roadmap; }
    public List<RoadmapGraphEdge> getEdges() { return edges; }
    public void setEdges(List<RoadmapGraphEdge> edges) { this.edges = edges; }

    public static class RoadmapGraphPhase {
        private String phase;
        private List<RoadmapGraphItem> items;

        public String getPhase() { return phase; }
        public void setPhase(String phase) { this.phase = phase; }
        public List<RoadmapGraphItem> getItems() { return items; }
        public void setItems(List<RoadmapGraphItem> items) { this.items = items; }
    }

    public static class RoadmapGraphItem {
        private String id;
        private String label;
        private String description;
        private String type;

        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public String getLabel() { return label; }
        public void setLabel(String label) { this.label = label; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        public String getType() { return type; }
        public void setType(String type) { this.type = type; }
    }

    public static class RoadmapGraphEdge {
        private String from;
        private String to;
        private String id;

        public String getFrom() { return from; }
        public void setFrom(String from) { this.from = from; }
        public String getTo() { return to; }
        public void setTo(String to) { this.to = to; }
        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
    }
}
