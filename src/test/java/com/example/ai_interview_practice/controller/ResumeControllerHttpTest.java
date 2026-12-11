package com.example.ai_interview_practice.controller;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import com.example.ai_interview_practice.entity.InterviewQuestion;
import com.example.ai_interview_practice.entity.Resume;
import com.example.ai_interview_practice.service.InterviewQuestionSaveService;
import com.example.ai_interview_practice.service.InterviewQuestionSaveService.SavedQuestion;
import com.example.ai_interview_practice.service.ResumeService;
import com.example.ai_interview_practice.service.InterviewQuestionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import static org.hamcrest.Matchers.contains;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ResumeController.class)
class ResumeControllerHttpTest {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private ResumeService resumeService;

	@MockitoBean
	private InterviewQuestionSaveService questionSaveService;

	@MockitoBean
	private InterviewQuestionService questionService;

	@Test
	void postReturnsQuestionFields() throws Exception {
		String resumeText = "Java で在庫管理システムを開発しました。";
		UUID resumeId = UUID.randomUUID();
		when(resumeService.findById(resumeId)).thenReturn(new Resume(resumeText, OffsetDateTime.now()));
		List<String> generated = List.of("担当した機能は何ですか？", "Java を選んだ理由は何ですか？", "どうテストしましたか？");
		when(questionService.generate(resumeText)).thenReturn(generated);
		when(questionSaveService.saveGeneratedQuestions(resumeId, generated)).thenReturn(List.of(
				new SavedQuestion(UUID.randomUUID(), generated.get(0), 1),
				new SavedQuestion(UUID.randomUUID(), generated.get(1), 2),
				new SavedQuestion(UUID.randomUUID(), generated.get(2), 3)));

		mockMvc.perform(post("/api/resumes/{id}/questions", resumeId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.questions[*].text").value(contains(generated.toArray(String[]::new))))
				.andExpect(jsonPath("$.questions[*].displayOrder").value(contains(1, 2, 3)))
				.andExpect(jsonPath("$.questions[0].id").isString())
				.andExpect(jsonPath("$.questions[1].id").isString())
				.andExpect(jsonPath("$.questions[2].id").isString());
	}

	@Test
	void postReturnsExistingErrorFormatWhenGenerationFails() throws Exception {
		String resumeText = "Resume for invalid generated questions";
		UUID resumeId = UUID.randomUUID();
		when(resumeService.findById(resumeId)).thenReturn(new Resume(resumeText, OffsetDateTime.now()));
		when(questionService.generate(resumeText)).thenThrow(
				new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Interview questions could not be generated."));

		mockMvc.perform(post("/api/resumes/{id}/questions", resumeId))
				.andExpect(status().isBadGateway())
				.andExpect(content().json("{\"status\":502,\"message\":\"An internal server error occurred.\"}", JsonCompareMode.STRICT));
	}

	@Test
	void getReturnsSavedQuestionFields() throws Exception {
		OffsetDateTime createdAt = OffsetDateTime.now();
		UUID resumeId = UUID.randomUUID();
		UUID questionId = UUID.randomUUID();
		InterviewQuestion question = new InterviewQuestion(resumeId, "面接質問", 1, createdAt);
		ReflectionTestUtils.setField(question, "id", questionId);
		when(resumeService.findQuestions(resumeId)).thenReturn(List.of(question));

		mockMvc.perform(get("/api/resumes/{id}/questions", resumeId))
				.andExpect(status().isOk())
				.andExpect(content().json("""
						{"questions":[{"id":"%s","text":"面接質問","displayOrder":1}]}
						""".formatted(question.getId()), JsonCompareMode.STRICT));
	}

	@Test
	void getsEmptyQuestionArrayForExistingResumeWithNoQuestions() throws Exception {
		UUID resumeId = UUID.randomUUID();
		when(resumeService.findQuestions(resumeId)).thenReturn(List.of());

		mockMvc.perform(get("/api/resumes/{id}/questions", resumeId))
				.andExpect(status().isOk())
				.andExpect(content().json("{\"questions\":[]}", JsonCompareMode.STRICT));
	}

	@Test
	void getsExistingErrorFormatForMissingResume() throws Exception {
		UUID resumeId = UUID.randomUUID();
		when(resumeService.findQuestions(resumeId))
				.thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Resume not found."));

		mockMvc.perform(get("/api/resumes/{id}/questions", resumeId))
				.andExpect(status().isNotFound())
				.andExpect(content().json("{\"status\":404,\"message\":\"Resume not found.\"}"));
	}

	@Test
	void getsExistingErrorFormatForInvalidResumeId() throws Exception {
		mockMvc.perform(get("/api/resumes/{id}/questions", "1-1-1-1-1"))
				.andExpect(status().isBadRequest())
				.andExpect(content().json("{\"status\":400,\"message\":\"Resume ID must be a UUID.\"}"));
	}

}
