package com.example.ai_interview_practice.controller;

import java.io.IOException;

import com.example.ai_interview_practice.service.PdfTextExtractionService;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ResumeController.class)
class ResumeControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private PdfTextExtractionService pdfTextExtractionService;

	@Test
	void pdfFileReturnsSizeAndText() throws Exception {
		MockMultipartFile file = new MockMultipartFile("file", "resume.pdf",
				MediaType.APPLICATION_PDF_VALUE, new byte[] { 1, 2, 3, 4 });
		when(pdfTextExtractionService.extractText(file.getBytes())).thenReturn("Resume text");

		mockMvc.perform(multipart("/api/resumes").file(file))
				.andExpect(status().isOk())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(content().json("{\"size\":4,\"text\":\"Resume text\"}"));
	}

	@Test
	void invalidPdfReturnsBadRequest() throws Exception {
		MockMultipartFile file = new MockMultipartFile("file", "resume.pdf",
				MediaType.APPLICATION_PDF_VALUE, new byte[] { 1 });
		when(pdfTextExtractionService.extractText(file.getBytes())).thenThrow(new IOException("Invalid PDF"));

		mockMvc.perform(multipart("/api/resumes").file(file))
				.andExpect(status().isBadRequest());
	}

	@Test
	void passwordProtectedPdfReturnsBadRequest() throws Exception {
		MockMultipartFile file = new MockMultipartFile("file", "resume.pdf",
				MediaType.APPLICATION_PDF_VALUE, new byte[] { 1 });
		when(pdfTextExtractionService.extractText(file.getBytes()))
				.thenThrow(InvalidPasswordException.class);

		mockMvc.perform(multipart("/api/resumes").file(file))
				.andExpect(status().isBadRequest());
	}

	@Test
	void blankTextReturnsUnprocessableContent() throws Exception {
		MockMultipartFile file = new MockMultipartFile("file", "resume.pdf",
				MediaType.APPLICATION_PDF_VALUE, new byte[] { 1 });
		when(pdfTextExtractionService.extractText(file.getBytes())).thenReturn(" \n\t");

		mockMvc.perform(multipart("/api/resumes").file(file))
				.andExpect(status().is(422));
	}

	@Test
	void nonPdfContentTypeReturnsUnsupportedMediaType() throws Exception {
		MockMultipartFile file = new MockMultipartFile("file", "resume.pdf",
				MediaType.TEXT_PLAIN_VALUE, new byte[] { 1, 2, 3, 4 });

		mockMvc.perform(multipart("/api/resumes").file(file))
				.andExpect(status().isUnsupportedMediaType());
		verifyNoInteractions(pdfTextExtractionService);
	}

	@Test
	void nullContentTypeReturnsUnsupportedMediaType() throws Exception {
		MockMultipartFile file = new MockMultipartFile("file", "resume.pdf",
				null, new byte[] { 1, 2, 3, 4 });

		mockMvc.perform(multipart("/api/resumes").file(file))
				.andExpect(status().isUnsupportedMediaType());
		verifyNoInteractions(pdfTextExtractionService);
	}

	@Test
	void emptyFileReturnsBadRequest() throws Exception {
		MockMultipartFile file = new MockMultipartFile("file", "resume.txt",
				MediaType.TEXT_PLAIN_VALUE, new byte[0]);

		mockMvc.perform(multipart("/api/resumes").file(file))
				.andExpect(status().isBadRequest());
		verifyNoInteractions(pdfTextExtractionService);
	}

	@Test
	void missingFilePartReturnsBadRequest() throws Exception {
		mockMvc.perform(multipart("/api/resumes"))
				.andExpect(status().isBadRequest());
		verifyNoInteractions(pdfTextExtractionService);
	}
}
