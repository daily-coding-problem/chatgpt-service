package com.dcp.chatgpt_service.v1.controllers;

import com.dcp.chatgpt_service.v1.services.ChatGPTService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.web.ServerProperties;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;

/** Takes the form posts to the two routes whose body is the text itself, which ChatGPTControllerImpl would get re-encoded. */
@RestController
@RequestMapping(path = "/api/v1/chatgpt", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
public class FormPostController {

	private final ChatGPTService chatGPTService;
	private final long maxFormBytes;

	public FormPostController(ChatGPTService chatGPTService, ServerProperties serverProperties) {
		this.chatGPTService = chatGPTService;
		this.maxFormBytes = serverProperties.getTomcat().getMaxHttpFormPostSize().toBytes();
	}

	@PostMapping("/sendMessage")
	public ResponseEntity<String> sendMessage(HttpServletRequest request) throws IOException {
		return ResponseEntity.ok(chatGPTService.sendMessage(FormBody.read(request, maxFormBytes).text("message")));
	}

	@PostMapping("/generateImage")
	public ResponseEntity<String> generateImage(HttpServletRequest request) throws IOException {
		FormBody form = FormBody.read(request, maxFormBytes);
		String quality = request.getParameter("quality");
		return ResponseEntity.ok(chatGPTService.generateImage(form.text("prompt"), quality != null ? quality : form.field("quality")));
	}
}
