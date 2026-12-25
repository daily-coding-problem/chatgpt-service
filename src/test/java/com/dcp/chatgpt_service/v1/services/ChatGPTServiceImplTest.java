package com.dcp.chatgpt_service.v1.services;

import com.dcp.chatgpt_service.v1.config.ChatGPTProperties;
import com.dcp.chatgpt_service.v1.exceptions.ChatGPTException;
import com.dcp.chatgpt_service.v1.models.ChatRequest;
import com.dcp.chatgpt_service.v1.models.ChatResponse;
import com.dcp.chatgpt_service.v1.models.chat.ChatRole;
import com.dcp.chatgpt_service.v1.models.chat.MultiChatMessage;
import com.dcp.chatgpt_service.v1.models.image.ImageFormat;
import com.dcp.chatgpt_service.v1.models.image.ImageRequest;
import com.dcp.chatgpt_service.v1.models.image.ImageResponse;
import com.dcp.chatgpt_service.v1.models.image.ImageSize;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import java.io.IOException;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Runs the service against OpenAiStandIn, so a model name, request field, size or role that OpenAI would refuse fails here.
 */
public class ChatGPTServiceImplTest {

	private OpenAiStandIn openAi;
	private ChatGPTProperties properties;
	private ChatGPTServiceImpl service;

	@BeforeEach
	public void setUp() throws IOException {
		openAi = new OpenAiStandIn();

		properties = new ChatGPTProperties();
		properties.setApiKey(OpenAiStandIn.API_KEY);
		properties.getMulti().setUrl(openAi.baseUrl() + "/v1/chat/completions");
		properties.getImage().setUrl(openAi.baseUrl() + "/v1/images/generations");
		service = new ChatGPTServiceImpl(properties, new ChatGPTRestClient(new RestTemplate()));
	}

	@AfterEach
	public void tearDown() {
		openAi.close();
	}

	@Test
	public void sendMessageUsesCurrentChatModelWithLowercaseUserRoleAndNoReasoning() {
		String response = service.sendMessage("Say hello");

		assertEquals(OpenAiStandIn.CHAT_REPLY, response);
		assertEquals("gpt-5.6-terra", openAi.chatBodies().getFirst().path("model").asText());
		assertEquals("user", openAi.chatBodies().getFirst().path("messages").get(0).path("role").asText());
		assertEquals("none", openAi.chatBodies().getFirst().path("reasoning_effort").asText());
	}

	@Test
	public void sendChatRequestAnswersThroughChatCompletionsWithCompletionShape() {
		ChatResponse response = service.sendChatRequest(new ChatRequest(null, "Say hello", 500, 1.0, 1.0));

		assertEquals(OpenAiStandIn.CHAT_REPLY, response.getChoices().getFirst().getText());
		assertEquals("gpt-5.6-terra", openAi.chatBodies().getFirst().path("model").asText());
		assertEquals("none", openAi.chatBodies().getFirst().path("reasoning_effort").asText());
	}

	/** Intent: a model the caller names is not sent an effort it refuses (OpenAI: GPT-6.2 Sol rejects none). */
	@Test
	public void sendChatRequestLeavesReasoningEffortToOpenAiForAModelTheCallerNames() {
		ChatResponse response = service.sendChatRequest(new ChatRequest("gpt-6.2-sol", "Say hello", 500, null, null));

		assertEquals(OpenAiStandIn.CHAT_REPLY, response.getChoices().getFirst().getText());
		assertFalse(openAi.chatBodies().getFirst().has("reasoning_effort"));
	}

	@Test
	public void multiChatReadsLowercaseAssistantReply() {
		String response = service.multiChat(List.of(new MultiChatMessage(ChatRole.USER, "Hi")));

		assertEquals(OpenAiStandIn.CHAT_REPLY, response);
	}

	@Test
	public void replyCutOffByOutputLimitBeforeAnyTextIsAnError() {
		properties.setMaxTokens(5);

		ChatGPTException exception = assertThrows(ChatGPTException.class, () -> service.sendMessage("Say hello"));

		assertEquals("The reply reached the output limit before any text was produced; raise the max tokens setting.", exception.getMessage());
	}

	@Test
	public void generateImageUsesCurrentImageModelAndReturnsBase64() {
		String response = service.generateImage("A fox in snow");

		assertEquals(OpenAiStandIn.IMAGE_BASE64, response);
		assertEquals("gpt-image-2.6-flare", openAi.imageBodies().getFirst().path("model").asText());
	}

	@Test
	public void generateImagesReturnsOneBase64ImagePerRequestedImage() {
		List<String> images = service.generateImage("A fox in snow", 2, ImageSize.LARGE, ImageFormat.BASE64);

		assertEquals(List.of(OpenAiStandIn.IMAGE_BASE64, OpenAiStandIn.IMAGE_BASE64), images);
		assertEquals("1024x1024", openAi.imageBodies().getFirst().path("size").asText());
	}

	@Test
	public void generateImagesRefusesSizesTheImageModelDoesNotAcceptBeforeCallingOpenAi() {
		assertThrows(ChatGPTException.class, () -> service.generateImage("A fox in snow", 1, ImageSize.SMALL, ImageFormat.BASE64));
		assertThrows(ChatGPTException.class, () -> service.generateImage("A fox in snow", 1, ImageSize.MEDIUM, ImageFormat.BASE64));

		assertEquals(List.of(), openAi.imageBodies());
	}

	/** Intent: an image request naming no quality is sent at low quality, and a named quality is passed on. */
	@Test
	public void imageRequestsNamingNoQualityAreSentAtLowQuality() {
		service.generateImage("A fox in snow");
		service.generateImage("A fox in snow", 1, ImageSize.LARGE, ImageFormat.BASE64);
		service.generateImageResponse(new ImageRequest("gpt-image-2.6-flare", "A fox in snow", 1, null, "", null, null));

		assertEquals(List.of("low", "low", "low"), openAi.imageBodies().stream().map(body -> body.path("quality").asText()).toList());
	}

	@Test
	public void imageRequestsKeepTheQualityTheCallerNames() {
		service.generateImage("A fox in snow", "high");
		service.generateImage("A fox in snow", 1, ImageSize.LARGE, ImageFormat.BASE64, "auto");
		service.generateImageResponse(new ImageRequest("gpt-image-2.6-flare", "A fox in snow", 1, null, "medium", null, null));

		assertEquals(List.of("high", "auto", "medium"), openAi.imageBodies().stream().map(body -> body.path("quality").asText()).toList());
	}

	@Test
	public void standInRefusesASizeTheImageModelDoesNotAccept() {
		ImageRequest request = new ImageRequest("gpt-image-2.6-flare", "A fox in snow", 1, "256x256", null, null, null);

		assertThrows(HttpClientErrorException.class, () -> service.generateImageResponse(request));
	}

	@Test
	public void generateImagesRejectsUrlFormatBeforeCallingOpenAi() {
		assertThrows(ChatGPTException.class, () -> service.generateImage("A fox in snow", 1, ImageSize.LARGE, ImageFormat.URL));

		assertEquals(List.of(), openAi.imageBodies());
	}

	@Test
	public void imageCreatedTimeIsReadAsUnixSeconds() {
		ImageResponse response = service.generateImageResponse(new ImageRequest("gpt-image-2.6-flare", "A fox in snow", 1, null, null, null, null));

		assertEquals(Instant.parse("2026-01-01T00:00:00Z"), response.getCreated());
	}
}
