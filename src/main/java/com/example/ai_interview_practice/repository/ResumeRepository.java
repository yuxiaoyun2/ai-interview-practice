package com.example.ai_interview_practice.repository;

import java.util.UUID;

import com.example.ai_interview_practice.entity.Resume;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ResumeRepository extends JpaRepository<Resume, UUID> {
}
