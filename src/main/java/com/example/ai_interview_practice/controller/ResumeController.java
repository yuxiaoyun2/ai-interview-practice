package com.example.ai_interview_practice.controller;

import java.io.IOException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import com.example.ai_interview_practice.entity.Resume;
import com.example.ai_interview_practice.service.InterviewQuestionService;
import com.example.ai_interview_practice.service.ResumeService;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class ResumeController {

	private final ResumeService resumeService;
	private final InterviewQuestionService interviewQuestionService;

	public ResumeController(ResumeService resumeService, InterviewQuestionService interviewQuestionService) {
		this.resumeService = resumeService;
		this.interviewQuestionService = interviewQuestionService;
	}

	@PostMapping(value = "/api/resumes", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<ResumeUploadResponse> upload(@RequestParam("file") MultipartFile file) throws IOException {
		if (file.isEmpty()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The uploaded file is empty.");
		}
		if (!MediaType.APPLICATION_PDF_VALUE.equals(file.getContentType())) {
			throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Upload a PDF file with content type application/pdf.");
		}
		Resume resume = resumeService.extractAndSave(file.getBytes());
		return ResponseEntity.ok(new ResumeUploadResponse(file.getSize(), resume.getText(), resume.getId()));
	}

	@GetMapping("/api/resumes/{id}")
	public ResumeResponse getResume(@PathVariable("id") String id) {
		Resume resume = resumeService.findById(parseResumeId(id));
		return new ResumeResponse(resume.getId(), resume.getText(), resume.getCreatedAt());
	}

	@PostMapping("/api/resumes/{id}/questions")
	public InterviewQuestionsResponse generateQuestions(@PathVariable("id") String id) {
		Resume resume = resumeService.findById(parseResumeId(id));
		return new InterviewQuestionsResponse(interviewQuestionService.generate(resume.getText()));
	}

	private UUID parseResumeId(String id) {
		UUID resumeId;
		try {
			resumeId = UUID.fromString(id);
		} catch (IllegalArgumentException exception) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Resume ID must be a UUID.", exception);
		}
		if (!resumeId.toString().equalsIgnoreCase(id)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Resume ID must be a UUID.");
		}

		return resumeId;
	}

	public record ResumeUploadResponse(long size, String text, UUID id) {}

	public record ResumeResponse(UUID id, String text, OffsetDateTime createdAt) {}

	public record InterviewQuestionsResponse(List<String> questions) {}
}
