package com.example.ai_interview_practice.controller;

import java.io.IOException;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import com.example.ai_interview_practice.entity.Resume;
import com.example.ai_interview_practice.repository.ResumeRepository;
import com.example.ai_interview_practice.service.PdfTextExtractionService;
import com.example.ai_interview_practice.service.ResumeService;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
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
@Import(ResumeService.class)
class ResumeControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private PdfTextExtractionService pdfTextExtractionService;

	@MockitoBean
	private ResumeRepository resumeRepository;

	@Test
	void existingResumeReturnsIdTextAndCreatedAt() throws Exception {
		UUID id = UUID.fromString("876d4567-e89b-12d3-a456-426614174000");
		Resume resume = new Resume("Resume text", OffsetDateTime.parse("2026-12-10T10:15:30Z"));
		ReflectionTestUtils.setField(resume, "id", id);
		when(resumeRepository.findById(id)).thenReturn(Optional.of(resume));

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
		verifyNoInteractions(resumeRepository);
	}

	@Test
	void missingResumeReturnsNotFound() throws Exception {
		UUID id = UUID.randomUUID();
		when(resumeRepository.findById(id)).thenReturn(Optional.empty());

		mockMvc.perform(get("/api/resumes/{id}", id))
				.andExpect(status().isNotFound())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.status").value(404))
				.andExpect(jsonPath("$.message").value("Resume not found."));
		verify(resumeRepository).findById(id);
	}

	@Test
	void pdfFileIsSavedAndReturnsSizeTextAndId() throws Exception {
		MockMultipartFile file = new MockMultipartFile("file", "resume.pdf",
				MediaType.APPLICATION_PDF_VALUE, new byte[] { 1, 2, 3, 4 });
		when(pdfTextExtractionService.extractText(file.getBytes())).thenReturn("Resume text");
		UUID id = UUID.randomUUID();
		when(resumeRepository.save(any(Resume.class))).thenAnswer(invocation -> {
			Resume resume = invocation.getArgument(0);
			ReflectionTestUtils.setField(resume, "id", id);
			return resume;
		});
		ArgumentCaptor<Resume> savedResume = ArgumentCaptor.forClass(Resume.class);

		mockMvc.perform(multipart("/api/resumes").file(file))
				.andExpect(status().isOk())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(content().json("{\"size\":4,\"text\":\"Resume text\"}"))
				.andExpect(jsonPath("$.id").value(id.toString()));
		verify(resumeRepository).save(savedResume.capture());
		Resume resume = savedResume.getValue();
		assertThat(resume.getText()).isEqualTo("Resume text");
		assertThat(resume.getCreatedAt()).isNotNull();
	}

	@Test
	void invalidPdfReturnsBadRequest() throws Exception {
		MockMultipartFile file = new MockMultipartFile("file", "resume.pdf",
				MediaType.APPLICATION_PDF_VALUE, new byte[] { 1 });
		when(pdfTextExtractionService.extractText(file.getBytes())).thenThrow(new IOException("Invalid PDF"));

		mockMvc.perform(multipart("/api/resumes").file(file))
				.andExpect(status().isBadRequest())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.message").value("Invalid or password-protected PDF"));
		verifyNoInteractions(resumeRepository);
	}

	@Test
	void passwordProtectedPdfReturnsBadRequest() throws Exception {
		MockMultipartFile file = new MockMultipartFile("file", "resume.pdf",
				MediaType.APPLICATION_PDF_VALUE, new byte[] { 1 });
		when(pdfTextExtractionService.extractText(file.getBytes())).thenThrow(InvalidPasswordException.class);

		mockMvc.perform(multipart("/api/resumes").file(file))
				.andExpect(status().isBadRequest())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.message").value("Invalid or password-protected PDF"));
		verifyNoInteractions(resumeRepository);
	}

	@Test
	void unexpectedExceptionReturnsInternalServerError() throws Exception {
		MockMultipartFile file = new MockMultipartFile("file", "resume.pdf",
				MediaType.APPLICATION_PDF_VALUE, new byte[] { 1 });
		when(pdfTextExtractionService.extractText(file.getBytes()))
				.thenThrow(new IllegalStateException("Internal extraction failure"));

		mockMvc.perform(multipart("/api/resumes").file(file))
				.andExpect(status().isInternalServerError())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(content().json(
						"{\"status\":500,\"message\":\"An internal server error occurred.\"}"));
		verifyNoInteractions(resumeRepository);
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
		verifyNoInteractions(pdfTextExtractionService, resumeRepository);
	}

	@Test
	void blankTextReturnsUnprocessableContent() throws Exception {
		MockMultipartFile file = new MockMultipartFile("file", "resume.pdf",
				MediaType.APPLICATION_PDF_VALUE, new byte[] { 1 });
		when(pdfTextExtractionService.extractText(file.getBytes())).thenReturn(" \n\t");

		mockMvc.perform(multipart("/api/resumes").file(file))
				.andExpect(status().is(422))
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.status").value(422))
				.andExpect(jsonPath("$.message").value("PDF contains no extractable text"));
		verifyNoInteractions(resumeRepository);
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
		verifyNoInteractions(pdfTextExtractionService, resumeRepository);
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
		verifyNoInteractions(pdfTextExtractionService, resumeRepository);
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
		verifyNoInteractions(pdfTextExtractionService, resumeRepository);
	}

	@Test
	void missingFilePartReturnsBadRequest() throws Exception {
		mockMvc.perform(multipart("/api/resumes"))
				.andExpect(status().isBadRequest())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.message").value("Required part 'file' is not present."));
		verifyNoInteractions(pdfTextExtractionService, resumeRepository);
	}

	@Test
	void nonMultipartRequestReturnsJsonError() throws Exception {
		mockMvc.perform(post("/api/resumes").contentType(MediaType.TEXT_PLAIN).content("resume"))
				.andExpect(status().isUnsupportedMediaType())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.status").value(415))
				.andExpect(jsonPath("$.message").isNotEmpty());
		verifyNoInteractions(pdfTextExtractionService, resumeRepository);
	}
}
