package com.example.ai_interview_practice.service;

import java.io.IOException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import com.example.ai_interview_practice.entity.InterviewQuestion;
import com.example.ai_interview_practice.entity.Resume;
import com.example.ai_interview_practice.repository.InterviewQuestionRepository;
import com.example.ai_interview_practice.repository.ResumeRepository;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ResumeServiceTest {

	@Mock
	private PdfTextExtractionService pdfTextExtractionService;

	@Mock
	private ResumeRepository resumeRepository;

	@Mock
	private InterviewQuestionRepository questionRepository;

	@InjectMocks
	private ResumeService resumeService;

	@Test
	void savesExtractedTextWithCreationTimestamp() throws IOException {
		byte[] pdf = {1};
		when(pdfTextExtractionService.extractText(pdf)).thenReturn("Resume text");
		when(resumeRepository.save(any(Resume.class))).thenAnswer(invocation -> invocation.getArgument(0));

		Resume saved = resumeService.extractAndSave(pdf);

		assertThat(saved.getText()).isEqualTo("Resume text");
		assertThat(saved.getCreatedAt()).isNotNull();
	}

	@Test
	void rejectsPasswordProtectedPdfWithoutSaving() throws IOException {
		byte[] pdf = {1};
		when(pdfTextExtractionService.extractText(pdf)).thenThrow(InvalidPasswordException.class);

		assertThatExceptionOfType(ResponseStatusException.class)
				.isThrownBy(() -> resumeService.extractAndSave(pdf))
				.satisfies(error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
		verifyNoInteractions(resumeRepository);
	}

	@Test
	void rejectsBlankTextWithoutSaving() throws IOException {
		byte[] pdf = {1};
		when(pdfTextExtractionService.extractText(pdf)).thenReturn(" \n\t");

		assertThatExceptionOfType(ResponseStatusException.class)
				.isThrownBy(() -> resumeService.extractAndSave(pdf))
				.satisfies(error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT));
		verifyNoInteractions(resumeRepository);
	}

	@Test
	void returnsQuestionsForExistingResume() {
		UUID resumeId = UUID.randomUUID();
		InterviewQuestion question = new InterviewQuestion(resumeId, "Question?", 1, OffsetDateTime.now());
		when(resumeRepository.existsById(resumeId)).thenReturn(true);
		when(questionRepository.findByResumeIdOrderByCreatedAtAscDisplayOrderAscIdAsc(resumeId))
				.thenReturn(List.of(question));

		assertThat(resumeService.findQuestions(resumeId)).containsExactly(question);
	}

	@Test
	void returnsEmptyListForExistingResumeWithoutQuestions() {
		UUID resumeId = UUID.randomUUID();
		when(resumeRepository.existsById(resumeId)).thenReturn(true);
		when(questionRepository.findByResumeIdOrderByCreatedAtAscDisplayOrderAscIdAsc(resumeId))
				.thenReturn(List.of());

		assertThat(resumeService.findQuestions(resumeId)).isEmpty();
	}

	@Test
	void rejectsMissingResumeBeforeQueryingQuestions() {
		UUID resumeId = UUID.randomUUID();
		when(resumeRepository.existsById(resumeId)).thenReturn(false);

		assertThatExceptionOfType(ResponseStatusException.class)
				.isThrownBy(() -> resumeService.findQuestions(resumeId))
				.satisfies(error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
		verifyNoInteractions(questionRepository);
	}
}
