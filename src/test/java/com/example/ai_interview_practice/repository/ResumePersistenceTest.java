package com.example.ai_interview_practice.repository;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.UUID;

import com.example.ai_interview_practice.AiInterviewPracticeApplication;
import com.example.ai_interview_practice.entity.Resume;
import com.example.ai_interview_practice.service.ResumeService;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

class ResumePersistenceTest {

	@TempDir
	private Path databaseDirectory;

	@Test
	void savesOnlySuccessfullyExtractedNonblankText() throws IOException {
		try (ConfigurableApplicationContext application = startApplication()) {
			ResumeService service = application.getBean(ResumeService.class);
			ResumeRepository repository = application.getBean(ResumeRepository.class);
			byte[] blankPdf = createPdf("");

			assertThatExceptionOfType(ResponseStatusException.class)
					.isThrownBy(() -> service.extractAndSave(new byte[] { 1, 2, 3 }))
					.satisfies(error -> assertThat(error.getStatusCode().value()).isEqualTo(400));
			assertThatExceptionOfType(ResponseStatusException.class)
					.isThrownBy(() -> service.extractAndSave(blankPdf))
					.satisfies(error -> assertThat(error.getStatusCode().value()).isEqualTo(422));
			assertThat(repository.count()).isZero();

			Resume saved = service.extractAndSave(createPdf("Resume text"));
			assertThat(saved.getId()).isNotNull();
			Resume stored = repository.findById(saved.getId()).orElseThrow();
			assertThat(stored.getText().strip()).isEqualTo("Resume text");
			assertThat(stored.getCreatedAt()).isNotNull();
			assertThat(repository.count()).isEqualTo(1);
		}
	}

	@Test
	void retainsResumeWithCreationTimestampAfterRestart() {
		String text = "Résumé\nExperience\n" + "Project details. ".repeat(5_000);
		OffsetDateTime createdAt = OffsetDateTime.parse("2026-12-09T01:00:00Z");
		UUID id;
		try (ConfigurableApplicationContext application = startApplication()) {
			Resume saved = application.getBean(ResumeRepository.class).save(new Resume(text, createdAt));
			id = saved.getId();
			assertThat(id).isNotNull();
		}

		try (ConfigurableApplicationContext application = startApplication()) {
			Resume stored = application.getBean(ResumeRepository.class).findById(id).orElseThrow();

			assertThat(stored.getId()).isEqualTo(id);
			assertThat(stored.getText()).isEqualTo(text);
			assertThat(stored.getCreatedAt().toInstant()).isEqualTo(createdAt.toInstant());
		}
	}

	private byte[] createPdf(String text) throws IOException {
		try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
			PDPage page = new PDPage();
			document.addPage(page);
			if (!text.isEmpty()) {
				try (PDPageContentStream content = new PDPageContentStream(document, page)) {
					content.beginText();
					content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
					content.newLineAtOffset(72, 720);
					content.showText(text);
					content.endText();
				}
			}
			document.save(output);
			return output.toByteArray();
		}
	}

	private ConfigurableApplicationContext startApplication() {
		return new SpringApplicationBuilder(AiInterviewPracticeApplication.class)
				.web(WebApplicationType.NONE)
				.run("--spring.datasource.url=jdbc:h2:file:" + databaseDirectory.resolve("resumes"));
	}

}
