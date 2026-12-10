package com.example.ai_interview_practice.service;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.example.ai_interview_practice.AiInterviewPracticeApplication;
import com.example.ai_interview_practice.entity.Resume;
import com.example.ai_interview_practice.repository.ResumeRepository;
import com.example.ai_interview_practice.service.InterviewQuestionSaveService.SavedQuestion;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.tuple;

class InterviewQuestionSaveServiceTest {

	@Test
	void savesQuestionBatchesInOrderAndRollsBackOnlyTheFailedBatch() {
		try (ConfigurableApplicationContext application = new SpringApplicationBuilder(AiInterviewPracticeApplication.class)
				.web(WebApplicationType.NONE)
				.run("--spring.datasource.url=jdbc:h2:mem:question-save-test")) {
			ResumeRepository resumes = application.getBean(ResumeRepository.class);
			InterviewQuestionSaveService questions = application.getBean(InterviewQuestionSaveService.class);
			JdbcTemplate jdbc = application.getBean(JdbcTemplate.class);
			UUID resumeId = resumes.save(new Resume("Resume text", OffsetDateTime.now())).getId();
			String selectQuestions = """
					SELECT id, resume_id, CAST(question_text AS VARCHAR) AS question_text, display_order, created_at
					FROM interview_questions ORDER BY display_order, id
					""";

			List<SavedQuestion> saved = questions.saveGeneratedQuestions(resumeId, List.of("First?", "Second?", "Third?"));
			List<Map<String, Object>> original = jdbc.queryForList(selectQuestions);
			assertThat(saved).containsExactlyElementsOf(original.stream()
					.map(row -> new SavedQuestion((UUID) row.get("id"), (String) row.get("question_text"),
							(Integer) row.get("display_order")))
					.toList());
			assertThat(original)
					.extracting(row -> row.get("resume_id"), row -> row.get("question_text"),
							row -> row.get("display_order"))
					.containsExactly(tuple(resumeId, "First?", 1), tuple(resumeId, "Second?", 2),
							tuple(resumeId, "Third?", 3));
			assertThat(original).extracting(row -> row.get("id")).doesNotContainNull().doesNotHaveDuplicates();
			assertThat(original).extracting(row -> row.get("created_at")).doesNotContainNull();

			jdbc.execute("""
					ALTER TABLE interview_questions ADD CONSTRAINT test_question_length
					CHECK (CHAR_LENGTH(question_text) <= 10)
					""");
			assertThatExceptionOfType(DataIntegrityViolationException.class)
					.isThrownBy(() -> questions.saveGeneratedQuestions(resumeId,
							List.of("New first?", "New next?", "This third question fails to save.")));
			assertThat(jdbc.queryForList(selectQuestions)).isEqualTo(original);

			questions.saveGeneratedQuestions(resumeId, List.of("New first?", "New next?", "New last?"));
			assertThat(jdbc.queryForList(selectQuestions)).hasSize(6).containsAll(original);
		}
	}
}
