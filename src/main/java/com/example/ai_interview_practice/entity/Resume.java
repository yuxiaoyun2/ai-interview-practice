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
@Table(name = "resumes")
public class Resume {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@Lob
	@Column(name = "extracted_text", nullable = false)
	private String text;

	@Column(name = "created_at", nullable = false, updatable = false)
	private OffsetDateTime createdAt;

	protected Resume() {
	}

	public Resume(String text, OffsetDateTime createdAt) {
		this.text = text;
		this.createdAt = createdAt;
	}

	public UUID getId() {
		return id;
	}

	public String getText() {
		return text;
	}

	public OffsetDateTime getCreatedAt() {
		return createdAt;
	}
}
