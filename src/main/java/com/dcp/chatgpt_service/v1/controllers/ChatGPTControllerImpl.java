package com.dcp.chatgpt_service.v1.controllers;

import com.dcp.chatgpt_service.v1.exceptions.UnsupportedSettingException;
import com.dcp.chatgpt_service.v1.models.ChatRequest;
import com.dcp.chatgpt_service.v1.models.ChatResponse;
import com.dcp.chatgpt_service.v1.models.chat.MultiChatMessage;
import com.dcp.chatgpt_service.v1.models.chat.MultiChatRequest;
import com.dcp.chatgpt_service.v1.models.chat.MultiChatResponse;
import com.dcp.chatgpt_service.v1.models.image.ImageFormat;
import com.dcp.chatgpt_service.v1.models.image.ImageSize;
import com.dcp.chatgpt_service.v1.services.ChatGPTService;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/v1/chatgpt")
public class ChatGPTControllerImpl implements ChatGPTController {

	private final ChatGPTService chatGPTService;

	public ChatGPTControllerImpl(ChatGPTService chatGPTService) {
		this.chatGPTService = chatGPTService;
	}

	@PostMapping("/sendMessage")
	@Override
	public ResponseEntity<String> sendMessage(@RequestBody String message) {
		return ResponseEntity.ok(chatGPTService.sendMessage(message));
	}

	@PostMapping(path = "/sendMessage", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
	@Override
	public ResponseEntity<String> sendFormMessage(HttpServletRequest request) throws IOException {
		return sendMessage(FormBody.read(request).text("message"));
	}

	@PostMapping("/sendChatRequest")
	@Override
	public ResponseEntity<ChatResponse> sendChatRequest(@RequestBody ChatRequest chatRequest) {
		return ResponseEntity.ok(chatGPTService.sendChatRequest(chatRequest));
	}

	@PostMapping("/multiChat")
	@Override
	public ResponseEntity<String> multiChat(@RequestBody List<MultiChatMessage> messages) {
		return ResponseEntity.ok(chatGPTService.multiChat(messages));
	}

	@PostMapping("/multiChatRequest")
	@Override
	public ResponseEntity<MultiChatResponse> multiChatRequest(@RequestBody MultiChatRequest multiChatRequest) {
		return ResponseEntity.ok(chatGPTService.multiChatRequest(multiChatRequest));
	}

	@PostMapping("/generateImage")
	@Override
	public ResponseEntity<String> generateImage(@RequestBody String prompt,
												@RequestParam(required = false) String quality) {
		return ResponseEntity.ok(chatGPTService.generateImage(prompt, quality));
	}

	@PostMapping(path = "/generateImage", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
	@Override
	public ResponseEntity<String> generateImageFromForm(HttpServletRequest request) throws IOException {
		FormBody form = FormBody.read(request);
		String quality = request.getParameter("quality");
		return generateImage(form.text("prompt"), quality != null ? quality : form.field("quality"));
	}

	@PostMapping("/generateImages")
	@Override
	public ResponseEntity<List<String>> generateImages(@RequestParam String prompt,
													   @RequestParam Integer n,
													   @RequestParam ImageSize size,
													   @RequestParam ImageFormat format,
													   @RequestParam(required = false) String quality) {
		return ResponseEntity.ok(chatGPTService.generateImage(prompt, n, size, format, quality));
	}

	/** Spring leaves exception messages out of error responses, so the reason is returned here. */
	@ExceptionHandler(UnsupportedSettingException.class)
	public ProblemDetail refuseSetting(UnsupportedSettingException exception) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, exception.getMessage());
	}
}
