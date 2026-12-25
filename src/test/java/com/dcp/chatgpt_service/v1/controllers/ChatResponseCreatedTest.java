package com.dcp.chatgpt_service.v1.controllers;

import com.dcp.chatgpt_service.config.RESTConfig;
import com.dcp.chatgpt_service.v1.config.ChatGPTProperties;
import com.dcp.chatgpt_service.v1.services.ChatGPTRestClient;
import com.dcp.chatgpt_service.v1.services.ChatGPTServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.client.RestTemplate;

import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * OpenAI documents created as "The Unix timestamp (in seconds) of when the completion was created",
 * and a caller must get that same number. The bodies are the example responses from OpenAI's API reference.
 */
public class ChatResponseCreatedTest {

	private MockRestServiceServer openAI;
	private MockMvc service;

	@BeforeEach
	public void setUp() {
		RestTemplate restTemplate = new RESTConfig().restTemplate();
		openAI = MockRestServiceServer.bindTo(restTemplate).build();
		service = MockMvcBuilders.standaloneSetup(new ChatGPTControllerImpl(
			new ChatGPTServiceImpl(new ChatGPTProperties(), new ChatGPTRestClient(restTemplate)))).build();
	}

	/** sendChatRequest answers through chat completions, so its mocked reply is a chat completion with the same created time. */
	@Test
	public void completionKeepsCreatedAsUnixSeconds() throws Exception {
		openAI.expect(requestTo("https://api.openai.com/v1/chat/completions")).andRespond(withSuccess("""
			{
			  "id": "chatcmpl-uqkvlQyYK7bGYrRHQ0eXlWi7",
			  "object": "chat.completion",
			  "created": 1589478378,
			  "model": "gpt-5.6-terra",
			  "choices": [
			    {
			      "index": 0,
			      "message": {
			        "role": "assistant",
			        "content": "This is indeed a test"
			      },
			      "finish_reason": "stop"
			    }
			  ],
			  "usage": {
			    "prompt_tokens": 5,
			    "completion_tokens": 7,
			    "total_tokens": 12
			  }
			}
			""", MediaType.APPLICATION_JSON));

		service.perform(post("/api/v1/chatgpt/sendChatRequest")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"model": "gpt-5.6-terra", "prompt": "Say this is a test"}
					"""))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.created").value(1589478378))
			.andExpect(jsonPath("$.choices[0].text").value("This is indeed a test"));
	}

	@Test
	public void chatCompletionKeepsCreatedAsUnixSeconds() throws Exception {
		openAI.expect(requestTo("https://api.openai.com/v1/chat/completions")).andRespond(withSuccess("""
			{
			  "id": "chatcmpl-B9MBs8CjcvOU2jLn4n570S5qMJKcT",
			  "object": "chat.completion",
			  "created": 1741569952,
			  "model": "gpt-6.2-sol",
			  "choices": [
			    {
			      "index": 0,
			      "message": {
			        "role": "assistant",
			        "content": "Hello! How can I assist you today?"
			      },
			      "finish_reason": "stop"
			    }
			  ],
			  "usage": {
			    "prompt_tokens": 19,
			    "completion_tokens": 10,
			    "total_tokens": 29
			  },
			  "service_tier": "default"
			}
			""", MediaType.APPLICATION_JSON));

		service.perform(post("/api/v1/chatgpt/multiChatRequest")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"model": "gpt-6.2-sol", "messages": [{"role": "USER", "content": "Hello!"}]}
					"""))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.created").value(1741569952));
	}
}
