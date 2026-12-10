package com.example.ai_interview_practice.service;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.example.ai_interview_practice.entity.InterviewQuestion;
import com.example.ai_interview_practice.repository.InterviewQuestionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InterviewQuestionSaveService {

	private final InterviewQuestionRepository interviewQuestionRepository;

	public InterviewQuestionSaveService(InterviewQuestionRepository interviewQuestionRepository) {
		this.interviewQuestionRepository = interviewQuestionRepository;
	}

	@Transactional
	public List<SavedQuestion> saveGeneratedQuestions(UUID resumeId, List<String> questions) {
		OffsetDateTime createdAt = OffsetDateTime.now(ZoneOffset.UTC);
		List<InterviewQuestion> questionsToSave = new ArrayList<>(questions.size());
		for (int index = 0; index < questions.size(); index++) {
			questionsToSave.add(new InterviewQuestion(resumeId, questions.get(index), index + 1, createdAt));
		}
		return interviewQuestionRepository.saveAll(questionsToSave).stream()
				.map(question -> new SavedQuestion(question.getId(), question.getText(), question.getDisplayOrder()))
				.toList();
	}

	public record SavedQuestion(UUID id, String text, int displayOrder) {}
}
