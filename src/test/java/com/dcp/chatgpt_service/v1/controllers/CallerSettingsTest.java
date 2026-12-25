package com.dcp.chatgpt_service.v1.controllers;

import com.dcp.chatgpt_service.v1.config.ChatGPTProperties;
import com.dcp.chatgpt_service.v1.services.ChatGPTRestClient;
import com.dcp.chatgpt_service.v1.services.ChatGPTServiceImpl;
import com.dcp.chatgpt_service.v1.services.OpenAiStandIn;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.client.RestTemplate;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Intent: every setting a caller gives that chat completions accepts is sent to OpenAI, and an image quality the
 * caller names is passed on. Requests enter through the HTTP routes and leave for OpenAiStandIn on 127.0.0.1.
 */
public class CallerSettingsTest {

	private static final JsonMapper JSON = new JsonMapper();

	private OpenAiStandIn openAi;
	private MockMvc service;

	@BeforeEach
	public void setUp() throws IOException {
		openAi = new OpenAiStandIn();

		ChatGPTProperties properties = new ChatGPTProperties();
		properties.setApiKey(OpenAiStandIn.API_KEY);
		properties.getMulti().setUrl(openAi.baseUrl() + "/v1/chat/completions");
		properties.getImage().setUrl(openAi.baseUrl() + "/v1/images/generations");
		service = MockMvcBuilders.standaloneSetup(new ChatGPTControllerImpl(
			new ChatGPTServiceImpl(properties, new ChatGPTRestClient(new RestTemplate())))).build();
	}

	@AfterEach
	public void tearDown() {
		openAi.close();
	}

	@Test
	public void sendChatRequestSendsEverySettingChatCompletionsAccepts() throws Exception {
		send("sendChatRequest", """
			{"prompt": "Name a sorting algorithm.", "max_tokens": 50, "temperature": 0.2, "top_p": 0.9, "n": 2,
			 "stop": ["\\n", "END"], "presence_penalty": 0.5, "frequency_penalty": -0.5, "logit_bias": {"50256": -100},
			 "user": "user-1234", "stream": false, "seed": 7, "logprobs": 3, "reasoning_effort": "low",
			 "suffix": "!", "best_of": 2, "echo": true}
			""").andExpect(status().isOk());

		assertEquals(json("""
			{"model": "gpt-5.6-terra", "messages": [{"role": "user", "content": "Name a sorting algorithm."}],
			 "max_completion_tokens": 50, "temperature": 0.2, "top_p": 0.9, "n": 2, "stop": ["\\n", "END"],
			 "presence_penalty": 0.5, "frequency_penalty": -0.5, "logit_bias": {"50256": -100}, "user": "user-1234",
			 "stream": false, "seed": 7, "logprobs": true, "top_logprobs": 3, "reasoning_effort": "low"}
			"""), openAi.chatBodies().getFirst());
	}

	@Test
	public void multiChatRequestSendsEverySettingAndTheOlderTokenLimitName() throws Exception {
		String settings = """
			"model": "gpt-6.2-sol", "messages": [{"role": "user", "content": "Hi"}], "stop": "END", "seed": 7,
			"response_format": {"type": "json_object"}, "metadata": {"ticket": "42"}, "store": false,
			"tools": [{"type": "function", "function": {"name": "lookup"}}], "tool_choice": "auto", "verbosity": "low"
			""";

		send("multiChatRequest", "{" + settings + ", \"max_tokens\": 64}").andExpect(status().isOk());

		assertEquals(json("{" + settings + ", \"max_completion_tokens\": 64}"), openAi.chatBodies().getFirst());
	}

	@Test
	public void theCurrentTokenLimitNameWinsOverTheOlderOne() throws Exception {
		send("multiChatRequest", """
			{"model": "gpt-5.6-terra", "messages": [{"role": "user", "content": "Hi"}], "max_completion_tokens": 80, "max_tokens": 64}
			""").andExpect(status().isOk());
		send("sendChatRequest", """
			{"prompt": "Hi", "max_tokens": 64, "max_completion_tokens": 80}
			""").andExpect(status().isOk());

		assertEquals(List.of(80, 80), openAi.chatBodies().stream().map(body -> body.path("max_completion_tokens").asInt()).toList());
	}

	@Test
	public void repliesKeepWhatTheSettingsAskedFor() throws Exception {
		send("multiChatRequest", """
			{"model": "gpt-5.6-terra", "messages": [{"role": "user", "content": "Hi"}],
			 "tools": [{"type": "function", "function": {"name": "lookup"}}]}
			""")
			.andExpect(jsonPath("$.choices[0].message.tool_calls[0].function.name").value("lookup"));
		send("multiChatRequest", """
			{"model": "gpt-5.6-terra", "messages": [{"role": "user", "content": "Hi"}], "logprobs": true}
			""")
			.andExpect(jsonPath("$.choices[0].logprobs.content[0].logprob").value(-0.25));
		send("sendChatRequest", """
			{"prompt": "Hi", "logprobs": 1}
			""")
			.andExpect(jsonPath("$.choices[0].logprobs.content[0].logprob").value(-0.25));
	}

	/** A stream the service cannot read would be billed and lost, so it is refused with the reason. */
	@Test
	public void streamingIsRefusedWithAReasonBeforeCallingOpenAi() throws Exception {
		for (String route : List.of("sendChatRequest", "multiChatRequest")) {
			send(route, """
				{"prompt": "Hi", "model": "gpt-5.6-terra", "messages": [{"role": "user", "content": "Hi"}], "stream": true}
				""")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value("The service answers with one complete reply and cannot stream; leave stream out or set it to false."));
		}

		assertEquals(List.of(), openAi.chatBodies());
	}

	@Test
	public void sendChatRequestRefusesSettingsWhoseAnswerItCannotReturn() throws Exception {
		send("sendChatRequest", """
			{"prompt": "Hi", "tools": [{"type": "function", "function": {"name": "lookup"}}]}
			""")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.detail").value("sendChatRequest cannot return what tools asks for; use multiChatRequest."));

		assertEquals(List.of(), openAi.chatBodies());
	}

	@Test
	public void imageRoutesPassOnTheQualityTheCallerNames() throws Exception {
		service.perform(post("/api/v1/chatgpt/generateImage").param("quality", "high")
			.contentType(MediaType.TEXT_PLAIN).content("A lighthouse")).andExpect(status().isOk());
		service.perform(post("/api/v1/chatgpt/generateImages?prompt=A%20lighthouse&n=2&size=LARGE&format=BASE64&quality=medium"))
			.andExpect(status().isOk());

		assertEquals(List.of("high", "medium"), openAi.imageBodies().stream().map(body -> body.path("quality").asText()).toList());
	}

	private ResultActions send(String route, String body) throws Exception {
		return service.perform(post("/api/v1/chatgpt/" + route).contentType(MediaType.APPLICATION_JSON).content(body));
	}

	private static JsonNode json(String body) throws JsonProcessingException {
		return JSON.readTree(body);
	}
}
