package com.dcp.chatgpt_service.v1.services;

import com.dcp.chatgpt_service.v1.config.ChatGPTProperties;
import com.dcp.chatgpt_service.v1.exceptions.ChatGPTException;
import com.dcp.chatgpt_service.v1.models.ChatRequest;
import com.dcp.chatgpt_service.v1.models.ChatResponse;
import com.dcp.chatgpt_service.v1.models.Choice;
import com.dcp.chatgpt_service.v1.models.chat.ChatRole;
import com.dcp.chatgpt_service.v1.models.chat.MultiChatMessage;
import com.dcp.chatgpt_service.v1.models.chat.MultiChatRequest;
import com.dcp.chatgpt_service.v1.models.chat.MultiChatResponse;
import com.dcp.chatgpt_service.v1.models.chat.MultiResponseChoice;
import com.dcp.chatgpt_service.v1.models.image.ImageFormat;
import com.dcp.chatgpt_service.v1.models.image.ImageRequest;
import com.dcp.chatgpt_service.v1.models.image.ImageResponse;
import com.dcp.chatgpt_service.v1.models.image.ImageSize;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpEntity;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Slf4j
@Service
public class ChatGPTServiceImpl implements ChatGPTService {

	private final ChatGPTProperties chatgptProperties;
	private final ChatGPTRestClient chatGPTRestClient;
	private final String authorization;

	public ChatGPTServiceImpl(@Qualifier("chatGPTProperties") ChatGPTProperties chatgptProperties, ChatGPTRestClient chatGPTRestClient) {
		this.chatgptProperties = chatgptProperties;
		this.chatGPTRestClient = chatGPTRestClient;
		this.authorization = "Bearer " + chatgptProperties.getApiKey();
	}

	/**
	 * Sends one user message to the chat completions endpoint. The legacy completions endpoint is no longer
	 * served for any current model, so every text call goes through chat completions.
	 */
	@Override
	public String sendMessage(String message) {
		List<MultiChatMessage> messages = List.of(new MultiChatMessage(ChatRole.USER, message));
		MultiChatRequest multiChatRequest = new MultiChatRequest(chatgptProperties.getModel(), messages, chatgptProperties.getMaxTokens(), chatgptProperties.getTemperature(), chatgptProperties.getTopP());
		multiChatRequest.setReasoningEffort(chatgptProperties.getReasoningEffort());
		MultiChatResponse multiChatResponse = this.getResponse(multiChatRequest, MultiChatResponse.class, chatgptProperties.getMulti().getUrl());

		return replyText(multiChatResponse.getChoices().getFirst());
	}

	/**
	 * Takes the completions-shaped request the caller sends and answers it through chat completions, keeping
	 * the completions response shape. The prompt becomes one user message, and the completions-only fields
	 * (suffix, best_of, echo, logprobs) have no chat equivalent and are not sent.
	 */
	@Override
	public ChatResponse sendChatRequest(ChatRequest chatRequest) {
		List<MultiChatMessage> messages = List.of(new MultiChatMessage(ChatRole.USER, chatRequest.getPrompt()));
		String model = Objects.requireNonNullElse(chatRequest.getModel(), chatgptProperties.getModel());
		MultiChatRequest multiChatRequest = new MultiChatRequest(model, messages, chatRequest.getMaxTokens(), chatRequest.getTemperature(), chatRequest.getTopP());
		multiChatRequest.setReasoningEffort(chatgptProperties.getReasoningEffort());
		MultiChatResponse multiChatResponse = this.getResponse(multiChatRequest, MultiChatResponse.class, chatgptProperties.getMulti().getUrl());

		ChatResponse chatResponse = new ChatResponse();
		chatResponse.setId(multiChatResponse.getId());
		chatResponse.setObject(multiChatResponse.getObject());
		chatResponse.setCreated(multiChatResponse.getCreated());
		chatResponse.setModel(multiChatResponse.getModel());
		chatResponse.setUsage(multiChatResponse.getUsage());
		chatResponse.setChoices(multiChatResponse.getChoices().stream().map(choice -> {
			Choice completionChoice = new Choice();
			completionChoice.setText(replyText(choice));
			completionChoice.setIndex(choice.getIndex());
			completionChoice.setFinishReason(choice.getFinishReason());
			return completionChoice;
		}).toList());

		return chatResponse;
	}

	@Override
	public String multiChat(List<MultiChatMessage> messages) {
		MultiChatRequest multiChatRequest = new MultiChatRequest(chatgptProperties.getMulti().getModel(), messages, chatgptProperties.getMulti().getMaxTokens(), chatgptProperties.getMulti().getTemperature(), chatgptProperties.getMulti().getTopP());
		multiChatRequest.setReasoningEffort(chatgptProperties.getMulti().getReasoningEffort());
		MultiChatResponse multiChatResponse = this.multiChatRequest(multiChatRequest);

		return replyText(multiChatResponse.getChoices().getFirst());
	}

	@Override
	public MultiChatResponse multiChatRequest(MultiChatRequest multiChatRequest) {
		return this.getResponse(multiChatRequest, MultiChatResponse.class, chatgptProperties.getMulti().getUrl());
	}

	/**
	 * Returns the image as base64 data. The current image models return base64 only, and no image URL.
	 */
	@Override
	public String generateImage(String prompt) {
		ImageRequest imageRequest = new ImageRequest(chatgptProperties.getImage().getModel(), prompt, null, null, null, null);
		ImageResponse imageResponse = this.generateImageResponse(imageRequest);

		return imageResponse.getData().getFirst().getB64Json();
	}

	@Override
	public List<String> generateImage(String prompt, Integer n, ImageSize size, ImageFormat format) {
		if (format.equals(ImageFormat.URL)) {
			throw new ChatGPTException("The image models return base64 data only; request the BASE64 format instead.");
		}
		if (!size.acceptedByImageModel()) {
			throw new ChatGPTException("The image model does not accept " + size.getSize() + "; use a size such as 1024x1024 instead.");
		}

		ImageRequest imageRequest = new ImageRequest(chatgptProperties.getImage().getModel(), prompt, n, size.getSize(), null, null);
		ImageResponse imageResponse = this.generateImageResponse(imageRequest);

		List<String> images = new ArrayList<>();

		imageResponse.getData().forEach(imageData -> images.add(imageData.getB64Json()));

		return images;
	}

	@Override
	public ImageResponse generateImageResponse(ImageRequest imageRequest) {
		return this.getResponse(imageRequest, ImageResponse.class, chatgptProperties.getImage().getUrl());
	}

	/**
	 * A reply that stops at the output limit before any text is produced is an error, not an empty answer.
	 */
	private static String replyText(MultiResponseChoice choice) {
		String content = choice.getMessage().getContent();
		if ("length".equals(choice.getFinishReason()) && (content == null || content.isEmpty())) {
			throw new ChatGPTException("The reply reached the output limit before any text was produced; raise the max tokens setting.");
		}
		return content;
	}

	private <T> T getResponse(Object request, Class<T> responseType, String url) {
		HttpEntity<?> httpEntity = new HttpEntity<>(request, chatGPTRestClient.createHeaders(authorization));

		return chatGPTRestClient.postForEntity(url, httpEntity, responseType);
	}
}
