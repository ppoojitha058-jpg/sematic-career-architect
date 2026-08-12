package com.career.architect.repository;

import com.career.architect.entity.ResumeData;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ResumeDataRepository extends JpaRepository<ResumeData, Long> {
}
