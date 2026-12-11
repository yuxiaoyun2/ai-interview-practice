package com.example.ai_interview_practice.repository;

import java.util.List;
import java.util.UUID;

import com.example.ai_interview_practice.entity.InterviewQuestion;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InterviewQuestionRepository extends JpaRepository<InterviewQuestion, UUID> {
	List<InterviewQuestion> findByResumeIdOrderByCreatedAtAscDisplayOrderAscIdAsc(UUID resumeId);
}
