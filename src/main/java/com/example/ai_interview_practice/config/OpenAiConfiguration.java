package com.example.ai_interview_practice.config;

import java.time.Duration;

import com.openai.client.OpenAIClient;
import com.openai.client.okhttp.OpenAIOkHttpClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;

@Configuration(proxyBeanMethods = false)
public class OpenAiConfiguration {

	@Bean
	@Lazy
	OpenAIClient openAiClient(@Value("${OPENAI_API_KEY:}") String apiKey) {
		if (apiKey.isBlank()) {
			throw new IllegalStateException("OPENAI_API_KEY must be set to generate interview questions.");
		}
		return OpenAIOkHttpClient.builder()
				.apiKey(apiKey)
				.timeout(Duration.ofSeconds(30))
				.maxRetries(0)
				.build();
	}
}
