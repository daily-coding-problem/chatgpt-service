package com.dcp.chatgpt_service.v1.services;

import com.dcp.chatgpt_service.v1.config.ChatGPTProperties;
import com.dcp.chatgpt_service.v1.exceptions.ChatGPTException;
import com.dcp.chatgpt_service.v1.models.chat.ChatRole;
import com.dcp.chatgpt_service.v1.models.chat.MultiChatMessage;
import com.dcp.chatgpt_service.v1.models.image.ImageFormat;
import com.dcp.chatgpt_service.v1.models.image.ImageRequest;
import com.dcp.chatgpt_service.v1.models.image.ImageResponse;
import com.dcp.chatgpt_service.v1.models.image.ImageSize;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestTemplate;

import java.io.IOException;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Runs the service against OpenAiStandIn, so a model name, request field or role that OpenAI would refuse fails here.
 */
public class ChatGPTServiceImplTest {

	private OpenAiStandIn openAi;
	private ChatGPTServiceImpl service;

	@BeforeEach
	public void setUp() throws IOException {
		openAi = new OpenAiStandIn();

		ChatGPTProperties properties = new ChatGPTProperties();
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
	public void sendMessageUsesCurrentChatModelWithLowercaseUserRole() {
		String response = service.sendMessage("Say hello");

		assertEquals(OpenAiStandIn.CHAT_REPLY, response);
		assertEquals("gpt-5.6-terra", openAi.chatBodies().getFirst().path("model").asText());
		assertEquals("user", openAi.chatBodies().getFirst().path("messages").get(0).path("role").asText());
	}

	@Test
	public void multiChatReadsLowercaseAssistantReply() {
		String response = service.multiChat(List.of(new MultiChatMessage(ChatRole.USER, "Hi")));

		assertEquals(OpenAiStandIn.CHAT_REPLY, response);
	}

	@Test
	public void generateImageUsesCurrentImageModelAndReturnsBase64() {
		String response = service.generateImage("A fox in snow");

		assertEquals(OpenAiStandIn.IMAGE_BASE64, response);
		assertEquals("gpt-image-2.6-flare", openAi.imageBodies().getFirst().path("model").asText());
	}

	@Test
	public void generateImagesReturnsOneBase64ImagePerRequestedImage() {
		List<String> images = service.generateImage("A fox in snow", 2, ImageSize.SMALL, ImageFormat.BASE64);

		assertEquals(List.of(OpenAiStandIn.IMAGE_BASE64, OpenAiStandIn.IMAGE_BASE64), images);
		assertEquals("256x256", openAi.imageBodies().getFirst().path("size").asText());
	}

	@Test
	public void generateImagesRejectsUrlFormatBeforeCallingOpenAi() {
		assertThrows(ChatGPTException.class, () -> service.generateImage("A fox in snow", 1, ImageSize.LARGE, ImageFormat.URL));

		assertEquals(List.of(), openAi.imageBodies());
	}

	@Test
	public void imageCreatedTimeIsReadAsUnixSeconds() {
		ImageResponse response = service.generateImageResponse(new ImageRequest("gpt-image-2.6-flare", "A fox in snow", 1, null, null, null));

		assertEquals(Instant.parse("2026-01-01T00:00:00Z"), response.getCreated());
	}
}
