package com.career.architect.repository;

import com.career.architect.entity.Resume;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface ResumeRepository extends JpaRepository<Resume, Long> {
    Optional<Resume> findTopByUserIdOrderByUpdatedAtDesc(Long userId);
    Optional<Resume> findTopByOrderByUpdatedAtDesc();
}
