package com.example.ai_interview_practice.controller;

import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import com.example.ai_interview_practice.entity.InterviewQuestion;
import com.example.ai_interview_practice.entity.Resume;
import com.example.ai_interview_practice.repository.InterviewQuestionRepository;
import com.example.ai_interview_practice.repository.ResumeRepository;
import com.example.ai_interview_practice.service.InterviewQuestionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:resume-controller-test")
@AutoConfigureMockMvc
class ResumeControllerIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ResumeRepository resumeRepository;

	@Autowired
	private InterviewQuestionRepository questionRepository;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@MockitoBean
	private InterviewQuestionService questionService;

	@Test
	void generatesOutsideTransactionAndReturnsCommittedQuestionsInDisplayOrder() throws Exception {
		String resumeText = "Java で在庫管理システムを開発しました。";
		UUID resumeId = resumeRepository.save(new Resume(resumeText, OffsetDateTime.now())).getId();
		List<String> generated = List.of("担当した機能は何ですか？", "Java を選んだ理由は何ですか？", "どうテストしましたか？");
		when(questionService.generate(resumeText)).thenAnswer(invocation -> {
			assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
			return generated;
		});

		var response = mockMvc.perform(post("/api/resumes/{id}/questions", resumeId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.questions[*].text").value(contains(generated.toArray(String[]::new))))
				.andExpect(jsonPath("$.questions[*].displayOrder").value(contains(1, 2, 3)));

		List<UUID> ids = jdbcTemplate.queryForList(
				"SELECT id FROM interview_questions WHERE resume_id = ? ORDER BY display_order", UUID.class, resumeId);
		assertThat(ids).hasSize(3);
		List<InterviewQuestion> saved = questionRepository.findAllById(ids).stream()
				.sorted(Comparator.comparingInt(InterviewQuestion::getDisplayOrder))
				.toList();
		assertThat(saved).extracting(InterviewQuestion::getText).containsExactlyElementsOf(generated);
		String[] savedIds = saved.stream().map(question -> question.getId().toString()).toArray(String[]::new);
		response.andExpect(jsonPath("$.questions[*].id").value(contains(savedIds)));

		clearInvocations(questionService);
		mockMvc.perform(get("/api/resumes/{id}/questions", resumeId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.questions[*].id").value(contains(savedIds)))
				.andExpect(jsonPath("$.questions[*].text").value(contains(generated.toArray(String[]::new))))
				.andExpect(jsonPath("$.questions[*].displayOrder").value(contains(1, 2, 3)));
		verifyNoInteractions(questionService);
	}

	@Test
	void leavesDatabaseEmptyForResumeWhenGenerationRejectsQuestions() throws Exception {
		String resumeText = "Resume for invalid generated questions";
		UUID resumeId = resumeRepository.save(new Resume(resumeText, OffsetDateTime.now())).getId();
		when(questionService.generate(resumeText)).thenThrow(
				new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Interview questions could not be generated."));

		mockMvc.perform(post("/api/resumes/{id}/questions", resumeId))
				.andExpect(status().isBadGateway());

		assertThat(jdbcTemplate.queryForList(
				"SELECT id FROM interview_questions WHERE resume_id = ?", UUID.class, resumeId)).isEmpty();
	}

}
