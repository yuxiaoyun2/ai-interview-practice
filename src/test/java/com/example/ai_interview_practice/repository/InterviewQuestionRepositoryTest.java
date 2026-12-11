package com.example.ai_interview_practice.repository;

import java.time.OffsetDateTime;
import java.util.UUID;

import com.example.ai_interview_practice.entity.InterviewQuestion;
import com.example.ai_interview_practice.entity.Resume;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE,
		properties = "spring.datasource.url=jdbc:h2:mem:question-repository-test")
@Transactional
class InterviewQuestionRepositoryTest {

	@Autowired
	private InterviewQuestionRepository questionRepository;

	@Autowired
	private ResumeRepository resumeRepository;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Test
	void findsOnlyMatchingQuestionsInCreationDisplayAndIdOrder() {
		UUID resumeId = resumeRepository.saveAndFlush(new Resume("Requested resume", OffsetDateTime.now())).getId();
		UUID otherResumeId = resumeRepository.saveAndFlush(new Resume("Other resume", OffsetDateTime.now())).getId();
		OffsetDateTime earlier = OffsetDateTime.parse("2026-12-10T00:00:00Z");
		OffsetDateTime later = earlier.plusDays(1);
		UUID laterId = UUID.randomUUID();
		UUID earlierThirdId = UUID.randomUUID();
		UUID lowerId = UUID.fromString("00000000-0000-0000-0000-000000000001");
		UUID higherId = UUID.fromString("00000000-0000-0000-0000-000000000002");
		insertQuestion(laterId, resumeId, "Later first", 1, later);
		insertQuestion(earlierThirdId, resumeId, "Earlier third", 3, earlier);
		insertQuestion(higherId, resumeId, "Earlier second with higher ID", 2, earlier);
		insertQuestion(lowerId, resumeId, "Earlier second with lower ID", 2, earlier);
		insertQuestion(UUID.randomUUID(), otherResumeId, "Another resume's question", 1, earlier);


		assertThat(questionRepository.findByResumeIdOrderByCreatedAtAscDisplayOrderAscIdAsc(resumeId))
				.extracting(InterviewQuestion::getId)
				.containsExactly(lowerId, higherId, earlierThirdId, laterId);
	}

	private void insertQuestion(UUID id, UUID resumeId, String text, int displayOrder, OffsetDateTime createdAt) {
		jdbcTemplate.update("""
				INSERT INTO interview_questions (id, resume_id, question_text, display_order, created_at)
				VALUES (?, ?, ?, ?, ?)
				""", id, resumeId, text, displayOrder, createdAt);
	}

}
