package com.career.architect.repository;

import com.career.architect.entity.RoadmapCache;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface RoadmapCacheRepository extends MongoRepository<RoadmapCache, String> {
}
