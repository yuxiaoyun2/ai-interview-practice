package com.example.ai_interview_practice.service;

import java.io.IOException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import com.example.ai_interview_practice.entity.Resume;
import com.example.ai_interview_practice.repository.ResumeRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ResumeService {

	private final PdfTextExtractionService pdfTextExtractionService;
	private final ResumeRepository resumeRepository;

	public ResumeService(PdfTextExtractionService pdfTextExtractionService, ResumeRepository resumeRepository) {
		this.pdfTextExtractionService = pdfTextExtractionService;
		this.resumeRepository = resumeRepository;
	}

	public Resume extractAndSave(byte[] pdf) {
		String text;
		try {
			text = pdfTextExtractionService.extractText(pdf);
		} catch (IOException exception) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid or password-protected PDF", exception);
		}
		if (text.isBlank()) {
			throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "PDF contains no extractable text");
		}
		return resumeRepository.save(new Resume(text, OffsetDateTime.now(ZoneOffset.UTC)));
	}

	public Resume findById(UUID id) {
		return resumeRepository.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Resume not found."));
	}
}
