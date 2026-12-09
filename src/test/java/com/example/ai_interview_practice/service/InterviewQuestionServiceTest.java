package com.example.ai_interview_practice.service;

import java.io.InterruptedIOException;
import java.net.SocketTimeoutException;
import java.util.stream.Stream;

import com.example.ai_interview_practice.service.InterviewQuestionService.GeneratedQuestions;
import com.openai.client.OpenAIClient;
import com.openai.core.ObjectMappers;
import com.openai.errors.OpenAIInvalidDataException;
import com.openai.errors.OpenAIException;
import com.openai.errors.OpenAIIoException;
import com.openai.errors.OpenAIServiceException;
import com.openai.models.responses.Response;
import com.openai.models.responses.StructuredResponse;
import com.openai.models.responses.StructuredResponseCreateParams;
import com.openai.services.blocking.ResponseService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class InterviewQuestionServiceTest {

	private final OpenAIClient client = mock(OpenAIClient.class);
	private final ResponseService responses = mock(ResponseService.class);
	private final InterviewQuestionService service = new InterviewQuestionService(client, "test-model");

	@BeforeEach
	void setUp() {
		when(client.responses()).thenReturn(responses);
	}

	@Test
	void generatesThreeJapaneseQuestionsFromResumeText() throws Exception {
		String resumeText = "在庫管理システムを Java で開発しました。";
		Response response = ObjectMappers.jsonMapper().readValue("""
				{
				  "output": [{
				    "type": "message",
				    "role": "assistant",
				    "content": [{
				      "type": "output_text",
				      "text": "{\\"first\\":\\"在庫管理システムで担当した機能は何ですか？\\",\\"second\\":\\"Javaを選んだ理由を教えてください。\\",\\"third\\":\\"在庫データの整合性をどのように確保しましたか？\\"}"
				    }]
				  }]
				}
				""", Response.class);
		when(responses.create(ArgumentMatchers.<StructuredResponseCreateParams<GeneratedQuestions>>any()))
				.thenReturn(new StructuredResponse<>(GeneratedQuestions.class, response));

		assertThat(service.generate(resumeText)).containsExactly(
				"在庫管理システムで担当した機能は何ですか？",
				"Javaを選んだ理由を教えてください。",
				"在庫データの整合性をどのように確保しましたか？");

		ArgumentCaptor<StructuredResponseCreateParams<GeneratedQuestions>> request = ArgumentCaptor.captor();
		verify(responses).create(request.capture());
		assertThat(request.getValue().rawParams().input().orElseThrow().asText()).isEqualTo(resumeText);
		assertThat(request.getValue().rawParams().model().orElseThrow().asString()).isEqualTo("test-model");
		assertThat(request.getValue().rawParams().store()).contains(false);
	}

	@Test
	void missingStructuredOutputReturnsBadGateway() throws Exception {
		Response response = ObjectMappers.jsonMapper().readValue("{\"output\":[]}", Response.class);
		when(responses.create(ArgumentMatchers.<StructuredResponseCreateParams<GeneratedQuestions>>any()))
				.thenReturn(new StructuredResponse<>(GeneratedQuestions.class, response));

		assertThatExceptionOfType(ResponseStatusException.class)
				.isThrownBy(() -> service.generate("Resume text"))
				.satisfies(error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY));
	}

	@Test
	void sdkFailureReturnsBadGatewayWithGenericMessage() {
		OpenAIException failure = new OpenAIInvalidDataException("Unexpected response data");
		when(responses.create(ArgumentMatchers.<StructuredResponseCreateParams<GeneratedQuestions>>any()))
				.thenThrow(failure);

		assertThatExceptionOfType(ResponseStatusException.class)
				.isThrownBy(() -> service.generate("Resume text"))
				.withCause(failure)
				.satisfies(error -> {
					assertThat(error.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY);
					assertThat(error.getReason()).isEqualTo("Interview questions could not be generated.");
				});
	}

	@Test
	void nonTimeoutIoFailureStillReturnsBadGateway() {
		when(responses.create(ArgumentMatchers.<StructuredResponseCreateParams<GeneratedQuestions>>any()))
				.thenThrow(new OpenAIIoException("Request interrupted", new InterruptedIOException("interrupted")));

		assertThatExceptionOfType(ResponseStatusException.class)
				.isThrownBy(() -> service.generate("Resume text"))
				.satisfies(error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY));
	}

	@ParameterizedTest
	@MethodSource("timeoutFailures")
	void openAiTimeoutReturnsGatewayTimeout(OpenAIException timeout) {
		when(responses.create(ArgumentMatchers.<StructuredResponseCreateParams<GeneratedQuestions>>any()))
				.thenThrow(timeout);

		assertThatExceptionOfType(ResponseStatusException.class)
				.isThrownBy(() -> service.generate("Resume text"))
				.withCause(timeout)
				.satisfies(error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.GATEWAY_TIMEOUT));
	}

	private static Stream<OpenAIException> timeoutFailures() {
		OpenAIServiceException requestTimeout = mock(OpenAIServiceException.class);
		when(requestTimeout.statusCode()).thenReturn(408);
		OpenAIServiceException gatewayTimeout = mock(OpenAIServiceException.class);
		when(gatewayTimeout.statusCode()).thenReturn(504);
		return Stream.of(
				new OpenAIIoException("Read failed", new SocketTimeoutException()),
				new OpenAIIoException("Request failed", new InterruptedIOException("timeout")),
				requestTimeout,
				gatewayTimeout);
	}

	@Test
	void blankQuestionReturnsBadGateway() throws Exception {
		Response response = ObjectMappers.jsonMapper().readValue("""
				{
				  "output": [{
				    "type": "message",
				    "content": [{
				      "type": "output_text",
				      "text": "{\\"first\\":\\"担当した業務は何ですか？\\",\\"second\\":\\"  \\",\\"third\\":\\"どのような成果を上げましたか？\\"}"
				    }]
				  }]
				}
				""", Response.class);
		when(responses.create(ArgumentMatchers.<StructuredResponseCreateParams<GeneratedQuestions>>any()))
				.thenReturn(new StructuredResponse<>(GeneratedQuestions.class, response));

		assertThatExceptionOfType(ResponseStatusException.class)
				.isThrownBy(() -> service.generate("Resume text"))
				.satisfies(error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY));
	}
}
