package com.career.architect.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.lang.Nullable;

@Document(collection = "roadmaps")
public class RoadmapCache {

    @Id
    private String skill;
    private @Nullable String json;

    public RoadmapCache() {
    }

    public RoadmapCache(String skill, String json) {
        this.skill = skill;
        this.json = json;
    }

    public String getSkill() {
        return skill;
    }

    public void setSkill(String skill) {
        this.skill = skill;
    }

    public @Nullable String getJson() {
        return json;
    }

    public void setJson(@Nullable String json) {
        this.json = json;
    }
}
