package com.career.architect.repository;

import com.career.architect.entity.UserProgress;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface UserProgressRepository extends JpaRepository<UserProgress, Long> {
    Optional<UserProgress> findTopByUserId(Long userId);
}
