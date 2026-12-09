package com.example.ai_interview_practice.controller;

import java.io.IOException;
import java.util.UUID;

import com.example.ai_interview_practice.entity.Resume;
import com.example.ai_interview_practice.service.ResumeService;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class ResumeController {

	private final ResumeService resumeService;

	public ResumeController(ResumeService resumeService) {
		this.resumeService = resumeService;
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

	public record ResumeUploadResponse(long size, String text, UUID id) {}
}
