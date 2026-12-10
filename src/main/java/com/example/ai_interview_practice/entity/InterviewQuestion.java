package com.example.ai_interview_practice.entity;

import java.time.OffsetDateTime;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;

@Entity
@Table(name = "interview_questions")
public class InterviewQuestion {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@Column(name = "resume_id", nullable = false)
	private UUID resumeId;

	@Lob
	@Column(name = "question_text", nullable = false)
	private String text;

	@Column(name = "display_order", nullable = false)
	private int displayOrder;

	@Column(name = "created_at", nullable = false, updatable = false)
	private OffsetDateTime createdAt;

	protected InterviewQuestion() {
	}

	public InterviewQuestion(UUID resumeId, String text, int displayOrder, OffsetDateTime createdAt) {
		this.resumeId = resumeId;
		this.text = text;
		this.displayOrder = displayOrder;
		this.createdAt = createdAt;
	}

	public UUID getId() {
		return id;
	}

	public String getText() {
		return text;
	}

	public int getDisplayOrder() {
		return displayOrder;
	}
}
