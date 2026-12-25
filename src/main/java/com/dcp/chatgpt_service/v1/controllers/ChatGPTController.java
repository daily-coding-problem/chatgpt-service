package com.dcp.chatgpt_service.v1.controllers;

import com.dcp.chatgpt_service.v1.models.ChatRequest;
import com.dcp.chatgpt_service.v1.models.ChatResponse;
import com.dcp.chatgpt_service.v1.models.chat.MultiChatMessage;
import com.dcp.chatgpt_service.v1.models.chat.MultiChatRequest;
import com.dcp.chatgpt_service.v1.models.chat.MultiChatResponse;
import com.dcp.chatgpt_service.v1.models.image.ImageFormat;
import com.dcp.chatgpt_service.v1.models.image.ImageSize;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.List;

public interface ChatGPTController {

	ResponseEntity<String> sendMessage(@RequestBody String message);

	ResponseEntity<String> sendFormMessage(HttpServletRequest request) throws IOException;

	ResponseEntity<ChatResponse> sendChatRequest(@RequestBody ChatRequest chatRequest);

	ResponseEntity<String> multiChat(@RequestBody List<MultiChatMessage> messages);

	ResponseEntity<MultiChatResponse> multiChatRequest(@RequestBody MultiChatRequest multiChatRequest);

	ResponseEntity<String> generateImage(@RequestBody String prompt,
										 @RequestParam(required = false) String quality);

	ResponseEntity<String> generateImageFromForm(HttpServletRequest request) throws IOException;

	ResponseEntity<List<String>> generateImages(@RequestParam String prompt,
												@RequestParam Integer n,
												@RequestParam ImageSize size,
												@RequestParam ImageFormat format,
												@RequestParam(required = false) String quality);
}
