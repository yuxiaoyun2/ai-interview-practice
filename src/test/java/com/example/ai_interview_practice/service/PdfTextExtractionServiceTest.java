package com.example.ai_interview_practice.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PdfTextExtractionServiceTest {

	private final PdfTextExtractionService service = new PdfTextExtractionService();

	@Test
	void extractsTextFromPdf() throws IOException {
		try (PDDocument document = new PDDocument()) {
			PDPage page = new PDPage();
			document.addPage(page);
			try (PDPageContentStream content = new PDPageContentStream(document, page)) {
				content.beginText();
				content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
				content.newLineAtOffset(72, 720);
				content.showText("Resume text");
				content.endText();
			}

			assertThat(service.extractText(toBytes(document)).strip()).isEqualTo("Resume text");
		}
	}

	@Test
	void returnsBlankTextForBlankPdf() throws IOException {
		try (PDDocument document = new PDDocument()) {
			document.addPage(new PDPage());

			assertThat(service.extractText(toBytes(document))).isBlank();
		}
	}

	@Test
	void rejectsInvalidPdf() {
		assertThatThrownBy(() -> service.extractText(new byte[] { 1, 2, 3 }))
				.isInstanceOf(IOException.class);
	}

	@Test
	void rejectsPasswordProtectedPdf() throws IOException {
		try (PDDocument document = new PDDocument()) {
			document.addPage(new PDPage());
			document.protect(new StandardProtectionPolicy("owner-password", "user-password", new AccessPermission()));
			byte[] pdf = toBytes(document);

			assertThatThrownBy(() -> service.extractText(pdf)).isInstanceOf(InvalidPasswordException.class);
		}
	}

	private byte[] toBytes(PDDocument document) throws IOException {
		try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
			document.save(output);
			return output.toByteArray();
		}
	}
}
