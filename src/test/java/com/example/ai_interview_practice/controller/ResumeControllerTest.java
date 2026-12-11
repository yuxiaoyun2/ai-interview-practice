package com.example.ai_interview_practice.controller;

import java.io.IOException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import com.example.ai_interview_practice.entity.Resume;
import com.example.ai_interview_practice.service.InterviewQuestionSaveService;
import com.example.ai_interview_practice.service.InterviewQuestionSaveService.SavedQuestion;
import com.example.ai_interview_practice.service.InterviewQuestionService;
import com.example.ai_interview_practice.service.ResumeService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import static org.hamcrest.Matchers.contains;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ResumeController.class)
class ResumeControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private ResumeService resumeService;

	@MockitoBean
	private InterviewQuestionService interviewQuestionService;

	@MockitoBean
	private InterviewQuestionSaveService interviewQuestionSaveService;

	@Test
	void gettingQuestionsDoesNotCallGenerationOrSave() throws Exception {
		UUID resumeId = UUID.randomUUID();
		when(resumeService.findQuestions(resumeId)).thenReturn(List.of());

		mockMvc.perform(get("/api/resumes/{id}/questions", resumeId))
				.andExpect(status().isOk());

		verifyNoInteractions(interviewQuestionService, interviewQuestionSaveService);
	}

	@Test
	void questionsForExistingResumeReturnJson() throws Exception {
		UUID id = UUID.randomUUID();
		String resumeText = "在庫管理システムを Java で開発しました。";
		when(resumeService.findById(id)).thenReturn(new Resume(resumeText, OffsetDateTime.now()));
		List<String> questions = List.of(
				"在庫管理システムで担当した機能は何ですか？",
				"Javaを選んだ理由を教えてください。",
				"在庫データの整合性をどのように確保しましたか？");
		when(interviewQuestionService.generate(resumeText)).thenReturn(questions);
		List<SavedQuestion> saved = List.of(
				new SavedQuestion(UUID.randomUUID(), questions.get(0), 1),
				new SavedQuestion(UUID.randomUUID(), questions.get(1), 2),
				new SavedQuestion(UUID.randomUUID(), questions.get(2), 3));
		when(interviewQuestionSaveService.saveGeneratedQuestions(id, questions)).thenReturn(saved);

		mockMvc.perform(post("/api/resumes/{id}/questions", id))
				.andExpect(status().isOk())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.questions.length()").value(3))
				.andExpect(jsonPath("$.questions[*].id").value(contains(
						saved.stream().map(question -> question.id().toString()).toArray(String[]::new))))
				.andExpect(jsonPath("$.questions[*].text").value(contains(questions.toArray(String[]::new))))
				.andExpect(jsonPath("$.questions[*].displayOrder").value(contains(1, 2, 3)));
		verify(interviewQuestionService).generate(resumeText);
		verify(interviewQuestionSaveService).saveGeneratedQuestions(id, questions);
	}

	@Test
	void questionsForMissingResumeReturnNotFoundWithoutGeneratingQuestions() throws Exception {
		UUID id = UUID.randomUUID();
		when(resumeService.findById(id))
				.thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Resume not found."));

		mockMvc.perform(post("/api/resumes/{id}/questions", id))
				.andExpect(status().isNotFound())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.status").value(404))
				.andExpect(jsonPath("$.message").value("Resume not found."));
		verifyNoInteractions(interviewQuestionService);
	}

	@Test
	void questionsForInvalidResumeIdReturnBadRequestWithoutGeneratingQuestions() throws Exception {
		mockMvc.perform(post("/api/resumes/{id}/questions", "not-a-uuid"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400));
		verifyNoInteractions(resumeService, interviewQuestionService);
	}

	@Test
	void questionGenerationFailureReturnsJsonBadGateway() throws Exception {
		UUID id = UUID.randomUUID();
		when(resumeService.findById(id)).thenReturn(new Resume("Resume text", OffsetDateTime.now()));
		when(interviewQuestionService.generate("Resume text")).thenThrow(
				new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Interview questions could not be generated.",
						new IllegalStateException("Private upstream error details")));

		mockMvc.perform(post("/api/resumes/{id}/questions", id))
				.andExpect(status().isBadGateway())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.status").value(502))
				.andExpect(jsonPath("$.message").value("An internal server error occurred."))
				.andExpect(jsonPath("$.cause").doesNotExist());
		verifyNoInteractions(interviewQuestionSaveService);
	}

	@Test
	void questionGenerationTimeoutReturnsJsonGatewayTimeout() throws Exception {
		UUID id = UUID.randomUUID();
		when(resumeService.findById(id)).thenReturn(new Resume("Resume text", OffsetDateTime.now()));
		when(interviewQuestionService.generate("Resume text"))
				.thenThrow(new ResponseStatusException(HttpStatus.GATEWAY_TIMEOUT, "Interview questions could not be generated.",
						new IllegalStateException("Private upstream timeout details")));

		mockMvc.perform(post("/api/resumes/{id}/questions", id))
				.andExpect(status().isGatewayTimeout())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.status").value(504))
				.andExpect(jsonPath("$.message").value("An upstream service timed out."))
				.andExpect(jsonPath("$.cause").doesNotExist());
	}

	@Test
	void existingResumeReturnsIdTextAndCreatedAt() throws Exception {
		UUID id = UUID.fromString("876d4567-e89b-12d3-a456-426614174000");
		Resume resume = new Resume("Resume text", OffsetDateTime.parse("2026-12-10T10:15:30Z"));
		ReflectionTestUtils.setField(resume, "id", id);
		when(resumeService.findById(id)).thenReturn(resume);

		mockMvc.perform(get("/api/resumes/{id}", "876D4567-E89B-12D3-A456-426614174000"))
				.andExpect(status().isOk())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.id").value(id.toString()))
				.andExpect(jsonPath("$.text").value("Resume text"))
				.andExpect(jsonPath("$.createdAt").value("2026-12-10T10:15:30Z"));
	}

	@ParameterizedTest
	@ValueSource(strings = { "not-a-uuid", "1-1-1-1-1" })
	void invalidResumeIdReturnsBadRequest(String id) throws Exception {
		mockMvc.perform(get("/api/resumes/{id}", id))
				.andExpect(status().isBadRequest())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.message").value("Resume ID must be a UUID."));
		verifyNoInteractions(resumeService);
	}

	@Test
	void missingResumeReturnsNotFound() throws Exception {
		UUID id = UUID.randomUUID();
		when(resumeService.findById(id))
				.thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Resume not found."));

		mockMvc.perform(get("/api/resumes/{id}", id))
				.andExpect(status().isNotFound())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.status").value(404))
				.andExpect(jsonPath("$.message").value("Resume not found."));
		verify(resumeService).findById(id);
	}

	@Test
	void pdfFileIsSavedAndReturnsSizeTextAndId() throws Exception {
		MockMultipartFile file = new MockMultipartFile("file", "resume.pdf",
				MediaType.APPLICATION_PDF_VALUE, new byte[] { 1, 2, 3, 4 });
		UUID id = UUID.randomUUID();
		Resume resume = new Resume("Resume text", OffsetDateTime.now());
		ReflectionTestUtils.setField(resume, "id", id);
		when(resumeService.extractAndSave(file.getBytes())).thenReturn(resume);

		mockMvc.perform(multipart("/api/resumes").file(file))
				.andExpect(status().isOk())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(content().json("{\"size\":4,\"text\":\"Resume text\"}"))
				.andExpect(jsonPath("$.id").value(id.toString()));
		verify(resumeService).extractAndSave(file.getBytes());
	}

	@Test
	void invalidPdfReturnsBadRequest() throws Exception {
		MockMultipartFile file = new MockMultipartFile("file", "resume.pdf",
				MediaType.APPLICATION_PDF_VALUE, new byte[] { 1 });
		when(resumeService.extractAndSave(file.getBytes())).thenThrow(
				new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid or password-protected PDF"));

		mockMvc.perform(multipart("/api/resumes").file(file))
				.andExpect(status().isBadRequest())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.message").value("Invalid or password-protected PDF"));
	}

	@Test
	void unexpectedExceptionReturnsInternalServerError() throws Exception {
		MockMultipartFile file = new MockMultipartFile("file", "resume.pdf",
				MediaType.APPLICATION_PDF_VALUE, new byte[] { 1 });
		when(resumeService.extractAndSave(file.getBytes()))
				.thenThrow(new IllegalStateException("Internal extraction failure"));

		mockMvc.perform(multipart("/api/resumes").file(file))
				.andExpect(status().isInternalServerError())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(content().json(
						"{\"status\":500,\"message\":\"An internal server error occurred.\"}"));
	}

	@Test
	void uploadReadFailureReturnsInternalServerError() throws Exception {
		MockMultipartFile file = new MockMultipartFile("file", "resume.pdf",
				MediaType.APPLICATION_PDF_VALUE, new byte[] { 1 }) {
			@Override
			public byte[] getBytes() throws IOException {
				throw new IOException("Internal upload read failure");
			}
		};

		mockMvc.perform(multipart("/api/resumes").file(file))
				.andExpect(status().isInternalServerError())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.status").value(500))
				.andExpect(jsonPath("$.message").value("An internal server error occurred."));
		verifyNoInteractions(resumeService);
	}

	@Test
	void blankTextReturnsUnprocessableContent() throws Exception {
		MockMultipartFile file = new MockMultipartFile("file", "resume.pdf",
				MediaType.APPLICATION_PDF_VALUE, new byte[] { 1 });
		when(resumeService.extractAndSave(file.getBytes())).thenThrow(
				new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "PDF contains no extractable text"));

		mockMvc.perform(multipart("/api/resumes").file(file))
				.andExpect(status().is(422))
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.status").value(422))
				.andExpect(jsonPath("$.message").value("PDF contains no extractable text"));
	}

	@Test
	void nonPdfContentTypeReturnsUnsupportedMediaType() throws Exception {
		MockMultipartFile file = new MockMultipartFile("file", "resume.pdf",
				MediaType.TEXT_PLAIN_VALUE, new byte[] { 1, 2, 3, 4 });

		mockMvc.perform(multipart("/api/resumes").file(file))
				.andExpect(status().isUnsupportedMediaType())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.status").value(415))
				.andExpect(jsonPath("$.message").value("Upload a PDF file with content type application/pdf."));
		verifyNoInteractions(resumeService);
	}

	@Test
	void nullContentTypeReturnsUnsupportedMediaType() throws Exception {
		MockMultipartFile file = new MockMultipartFile("file", "resume.pdf",
				null, new byte[] { 1, 2, 3, 4 });

		mockMvc.perform(multipart("/api/resumes").file(file))
				.andExpect(status().isUnsupportedMediaType())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.status").value(415))
				.andExpect(jsonPath("$.message").value("Upload a PDF file with content type application/pdf."));
		verifyNoInteractions(resumeService);
	}

	@Test
	void emptyFileReturnsBadRequest() throws Exception {
		MockMultipartFile file = new MockMultipartFile("file", "resume.txt",
				MediaType.TEXT_PLAIN_VALUE, new byte[0]);

		mockMvc.perform(multipart("/api/resumes").file(file))
				.andExpect(status().isBadRequest())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.message").value("The uploaded file is empty."));
		verifyNoInteractions(resumeService);
	}

	@Test
	void missingFilePartReturnsBadRequest() throws Exception {
		mockMvc.perform(multipart("/api/resumes"))
				.andExpect(status().isBadRequest())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.message").value("Required part 'file' is not present."));
		verifyNoInteractions(resumeService);
	}

	@Test
	void nonMultipartRequestReturnsJsonError() throws Exception {
		mockMvc.perform(post("/api/resumes").contentType(MediaType.TEXT_PLAIN).content("resume"))
				.andExpect(status().isUnsupportedMediaType())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.status").value(415))
				.andExpect(jsonPath("$.message").isNotEmpty());
		verifyNoInteractions(resumeService);
	}
}
