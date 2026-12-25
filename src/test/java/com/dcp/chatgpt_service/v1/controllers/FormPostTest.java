package com.dcp.chatgpt_service.v1.controllers;

import com.dcp.chatgpt_service.v1.services.OpenAiStandIn;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Intent, from the bug this fixes: a prompt or message posted as application/x-www-form-urlencoded reaches OpenAI
 * exactly as the caller typed it. Requests go through the real server, because it is the server that parses a form
 * body and lets it be read only once.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class FormPostTest {

	private static final int MAX_FORM_BYTES = 200 * 1024;
	private static final OpenAiStandIn OPEN_AI = startStandIn();
	private static final HttpClient CLIENT = HttpClient.newHttpClient();

	@LocalServerPort
	private int port;

	@DynamicPropertySource
	static void callTheStandIn(DynamicPropertyRegistry registry) {
		registry.add("server.tomcat.max-http-form-post-size", () -> MAX_FORM_BYTES + "B");
		registry.add("chatgpt.api-key", () -> OpenAiStandIn.API_KEY);
		registry.add("chatgpt.multi.url", () -> OPEN_AI.baseUrl() + "/v1/chat/completions");
		registry.add("chatgpt.image.url", () -> OPEN_AI.baseUrl() + "/v1/images/generations");
	}

	@BeforeEach
	public void forgetEarlierRequests() {
		OPEN_AI.chatBodies().clear();
		OPEN_AI.imageBodies().clear();
	}

	@AfterAll
	static void stopStandIn() {
		OPEN_AI.close();
	}

	/** What curl -d sends: the typed text itself, under the form content type. */
	@ParameterizedTest
	@ValueSource(strings = {
		"A lighthouse at dusk",
		"What's 2+2=4 & 50% off? naïve 灯台",
		"C++",
		"2+2",
		"prompt",
		"E=mc2",
		"Explain x=1&prompt=2&message=3 in a URL",
		"First line\nSecond line\n",
	})
	public void unencodedTextIsSentUnchanged(String typed) throws Exception {
		assertBothRoutesSend(typed, typed, typed);
	}

	@ParameterizedTest
	@ValueSource(strings = {"A lighthouse at dusk", "What's 2+2=4 & 50% off? naïve 灯台"})
	public void encodedTextIsDecoded(String typed) throws Exception {
		String encoded = URLEncoder.encode(typed, StandardCharsets.UTF_8);
		String spacesAsPercent20 = encoded.replace("+", "%20");

		assertBothRoutesSend(typed, encoded, encoded);
		assertBothRoutesSend(typed, spacesAsPercent20, spacesAsPercent20);
		assertBothRoutesSend(typed, "prompt=" + encoded, "message=" + encoded);
	}

	@Test
	public void unencodedTextInANamedFieldIsSentUnchanged() throws Exception {
		assertBothRoutesSend("2+2 at 50% off", "prompt=2+2 at 50% off", "message=2+2 at 50% off");
	}

	@Test
	public void aLongTextIsSentWhole() throws Exception {
		String typed = "word ".repeat(20_000);

		assertBothRoutesSend(typed, "prompt=" + typed.replace(" ", "+"), "message=" + typed.replace(" ", "%20"));
	}

	/** As servers parse a form: an empty part is skipped, and a name alone is a field with no value. */
	@ParameterizedTest
	@ValueSource(strings = {
		"prompt=A+lighthouse&&quality=high",
		"&prompt=A+lighthouse&quality=high&",
		"prompt=A+lighthouse&quality=high&flag",
		"flag&quality=high&prompt=A+lighthouse",
	})
	public void emptyPartsAndFieldsWithoutAValueLeaveTheOtherFieldsReadable(String body) throws Exception {
		assertEquals(200, post("generateImage", body));

		assertEquals(List.of("A lighthouse"), textAt("/prompt", OPEN_AI.imageBodies()));
		assertEquals(List.of("high"), textAt("/quality", OPEN_AI.imageBodies()));
	}

	@Test
	public void encodedFieldNamesAreRecognized() throws Exception {
		assertEquals(200, post("generateImage", "%70rompt=A+lighthouse&%71uality=high"));
		assertEquals(200, post("sendMessage", "%6Dessage=Hello+there"));

		assertEquals(List.of("A lighthouse"), textAt("/prompt", OPEN_AI.imageBodies()));
		assertEquals(List.of("high"), textAt("/quality", OPEN_AI.imageBodies()));
		assertEquals(List.of("Hello there"), textAt("/messages/0/content", OPEN_AI.chatBodies()));
	}

	/** The limit is the one the server is configured with, and the answer is the one generateImages gives such a form. */
	@Test
	public void aFormOverTheServersLimitIsRefusedBeforeCallingOpenAi() throws Exception {
		String atTheLimit = "a".repeat(MAX_FORM_BYTES);

		assertBothRoutesSend(atTheLimit, atTheLimit, atTheLimit);
		forgetEarlierRequests();

		assertEquals(400, post("generateImage", atTheLimit + "a"));
		assertEquals(400, post("sendMessage", atTheLimit + "a"));
		assertEquals(400, post("generateImages?n=1&size=LARGE&format=BASE64", "prompt=" + atTheLimit));
		assertEquals(List.of(), OPEN_AI.imageBodies());
		assertEquals(List.of(), OPEN_AI.chatBodies());
	}

	@Test
	public void theCharacterSetTheCallerNamesIsUsed() throws Exception {
		assertEquals(200, post("sendMessage", "message=na%EFve", "application/x-www-form-urlencoded; charset=ISO-8859-1"));

		assertEquals(List.of("naïve"), textAt("/messages/0/content", OPEN_AI.chatBodies()));
	}

	@Test
	public void theImageQualityIsReadFromTheFormOrTheQuery() throws Exception {
		assertEquals(200, post("generateImage", "prompt=A+lighthouse&quality=high"));
		assertEquals(200, post("generateImage?quality=medium", "A lighthouse"));

		assertEquals(List.of("A lighthouse", "A lighthouse"), textAt("/prompt", OPEN_AI.imageBodies()));
		assertEquals(List.of("high", "medium"), textAt("/quality", OPEN_AI.imageBodies()));
	}

	@ParameterizedTest
	@ValueSource(strings = {"", "prompt=&message=", "prompt&message&quality=high"})
	public void aFormWithoutTextIsRefusedBeforeCallingOpenAi(String body) throws Exception {
		assertEquals(400, post("generateImage", body));
		assertEquals(400, post("sendMessage", body));

		assertEquals(List.of(), OPEN_AI.imageBodies());
		assertEquals(List.of(), OPEN_AI.chatBodies());
	}

	private void assertBothRoutesSend(String typed, String imageBody, String messageBody) throws Exception {
		forgetEarlierRequests();

		assertEquals(200, post("generateImage", imageBody));
		assertEquals(200, post("sendMessage", messageBody));

		assertEquals(List.of(typed), textAt("/prompt", OPEN_AI.imageBodies()));
		assertEquals(List.of(typed), textAt("/messages/0/content", OPEN_AI.chatBodies()));
	}

	private int post(String route, String body) throws Exception {
		return post(route, body, "application/x-www-form-urlencoded");
	}

	private int post(String route, String body, String contentType) throws Exception {
		HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/v1/chatgpt/" + route))
			.header("Content-Type", contentType)
			.POST(HttpRequest.BodyPublishers.ofString(body))
			.build();
		return CLIENT.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
	}

	private static List<String> textAt(String pointer, List<JsonNode> bodies) {
		return bodies.stream().map(body -> body.at(pointer).asText()).toList();
	}

	private static OpenAiStandIn startStandIn() {
		try {
			return new OpenAiStandIn();
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}
}
