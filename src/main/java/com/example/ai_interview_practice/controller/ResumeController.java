package com.example.ai_interview_practice.controller;

import java.io.IOException;

import com.example.ai_interview_practice.service.PdfTextExtractionService;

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

	private final PdfTextExtractionService pdfTextExtractionService;

	public ResumeController(PdfTextExtractionService pdfTextExtractionService) {
		this.pdfTextExtractionService = pdfTextExtractionService;
	}

	@PostMapping(value = "/api/resumes", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<ResumeUploadResponse> upload(@RequestParam("file") MultipartFile file) throws IOException {
		if (file.isEmpty()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The uploaded file is empty.");
		}
		if (!MediaType.APPLICATION_PDF_VALUE.equals(file.getContentType())) {
			throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Upload a PDF file with content type application/pdf.");
		}
		byte[] pdf = file.getBytes();
		String text;
		try {
			text = pdfTextExtractionService.extractText(pdf);
		} catch (IOException exception) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid or password-protected PDF", exception);
		}
		if (text.isBlank()) {
			throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "PDF contains no extractable text");
		}
		return ResponseEntity.ok(new ResumeUploadResponse(file.getSize(), text));
	}

	public record ResumeUploadResponse(long size, String text) {}
}
