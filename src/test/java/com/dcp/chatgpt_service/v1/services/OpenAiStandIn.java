package com.dcp.chatgpt_service.v1.services;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A local stand-in for the two OpenAI endpoints the service calls. It answers like OpenAI does for the
 * request shape it accepts and rejects the rest with a 4xx, so a request OpenAI would refuse fails here too.
 * The model names are the ones OpenAI's published lists served when this stand-in was written
 * (https://developers.openai.com/api/docs/models and https://developers.openai.com/api/docs/deprecations).
 */
public final class OpenAiStandIn implements AutoCloseable {
	public static final String API_KEY = "test-key";
	static final String CHAT_REPLY = "Hello from the stand-in";
	static final String IMAGE_BASE64 = "aGVsbG8=";
	static final long CREATED_UNIX_SECONDS = 1767225600L;

	private static final JsonMapper JSON = JsonMapper.builder().findAndAddModules().build();
	private static final Set<String> CHAT_MODELS = Set.of("gpt-5.6-terra", "gpt-5.6-sol", "gpt-5.6-luna", "gpt-6.2-sol");
	// https://developers.openai.com/api/docs/guides/reasoning
	private static final Set<String> MODELS_REFUSING_NO_REASONING = Set.of("gpt-6.2-sol");
	private static final Set<String> IMAGE_MODELS = Set.of("gpt-image-2.6-flare", "gpt-image-2.6-sunburst", "gpt-image-2.5-sunburst", "gpt-image-2.5-flare");
	private static final Set<String> CHAT_ROLES = Set.of("system", "user", "assistant");
	private static final Set<String> REASONING_EFFORTS = Set.of("none", "low", "medium", "high", "xhigh", "max");
	private static final Set<String> STANDARD_IMAGE_SIZES = Set.of("auto", "1024x1024", "1024x1536", "1536x1024");
	private static final Pattern CUSTOM_IMAGE_SIZE = Pattern.compile("(\\d+)x(\\d+)");

	private final HttpServer server;
	private final List<JsonNode> chatBodies = new CopyOnWriteArrayList<>();
	private final List<JsonNode> imageBodies = new CopyOnWriteArrayList<>();

	public OpenAiStandIn() throws IOException {
		server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		server.createContext("/v1/chat/completions", exchange -> handle(exchange, chatBodies, this::chatCompletion));
		server.createContext("/v1/images/generations", exchange -> handle(exchange, imageBodies, this::imageGeneration));
		server.start();
	}

	public String baseUrl() {
		return "http://127.0.0.1:" + server.getAddress().getPort();
	}

	public List<JsonNode> chatBodies() {
		return chatBodies;
	}

	public List<JsonNode> imageBodies() {
		return imageBodies;
	}

	@Override
	public void close() {
		server.stop(0);
	}

	private void handle(HttpExchange exchange, List<JsonNode> received, Function<JsonNode, Reply> endpoint) throws IOException {
		if (!("Bearer " + API_KEY).equals(exchange.getRequestHeaders().getFirst("Authorization"))) {
			write(exchange, new Reply(401, error("Incorrect API key provided.")));
			return;
		}

		JsonNode body = JSON.readTree(exchange.getRequestBody());
		received.add(body);
		write(exchange, endpoint.apply(body));
	}

	private Reply chatCompletion(JsonNode body) {
		String model = body.path("model").asText();
		if (!CHAT_MODELS.contains(model)) {
			return new Reply(404, error("The model `" + model + "` does not exist or you do not have access to it."));
		}
		if (body.has("max_tokens")) {
			return new Reply(400, error("Unsupported parameter: 'max_tokens'. Use 'max_completion_tokens' instead."));
		}
		String reasoningEffort = body.path("reasoning_effort").asText("medium");
		if (!REASONING_EFFORTS.contains(reasoningEffort) || (reasoningEffort.equals("none") && MODELS_REFUSING_NO_REASONING.contains(model))) {
			return new Reply(400, error("Unsupported value for 'reasoning_effort': '" + reasoningEffort + "'."));
		}
		if (!body.path("messages").isArray() || body.path("messages").isEmpty()) {
			return new Reply(400, error("'messages' must be a non-empty array."));
		}
		for (JsonNode message : body.path("messages")) {
			String role = message.path("role").asText();
			if (!CHAT_ROLES.contains(role)) {
				return new Reply(400, error("Invalid value for 'role': '" + role + "'."));
			}
		}

		// A limit this small is used up before any text, as reasoning tokens do when the limit is too low.
		if (body.has("tools")) {
			return chatReply(toolCall(), "tool_calls", null, model);
		}
		if (body.path("max_completion_tokens").asInt(Integer.MAX_VALUE) < 10) {
			return chatReply(textMessage(""), "length", null, model);
		}
		return chatReply(textMessage(CHAT_REPLY), "stop", body.path("logprobs").asBoolean() ? logprobs() : null, model);
	}

	private static Map<String, Object> textMessage(String content) {
		return Map.of("role", "assistant", "content", content);
	}

	/** An assistant message that calls a function has null content. */
	private static Map<String, Object> toolCall() {
		Map<String, Object> message = new HashMap<>();
		message.put("role", "assistant");
		message.put("content", null);
		message.put("tool_calls", List.of(Map.of("id", "call_abc123", "type", "function",
			"function", Map.of("name", "lookup", "arguments", "{}"))));
		return message;
	}

	private static Map<String, Object> logprobs() {
		return Map.of("content", List.of(Map.of("token", "Hello", "logprob", -0.25, "top_logprobs", List.of())));
	}

	private static Reply chatReply(Map<String, Object> message, String finishReason, Map<String, Object> logprobs, String model) {
		Map<String, Object> choice = new HashMap<>(Map.of("index", 0, "message", message, "finish_reason", finishReason));
		if (logprobs != null) {
			choice.put("logprobs", logprobs);
		}
		return new Reply(200, json(Map.of(
			"id", "chatcmpl-standin",
			"object", "chat.completion",
			"created", CREATED_UNIX_SECONDS,
			"model", model,
			"choices", List.of(choice)
		)));
	}

	private Reply imageGeneration(JsonNode body) {
		String model = body.path("model").asText();
		if (!IMAGE_MODELS.contains(model)) {
			return new Reply(404, error("The model `" + model + "` does not exist or you do not have access to it."));
		}
		if (body.has("response_format")) {
			return new Reply(400, error("Unknown parameter: 'response_format'. GPT image models always return base64 data."));
		}

		String size = body.path("size").asText("auto");
		if (!acceptedImageSize(size)) {
			return new Reply(400, error("Invalid value for 'size': '" + size + "'."));
		}

		int n = body.path("n").asInt(1);
		if (n < 1 || n > 10) {
			return new Reply(400, error("'n' must be between 1 and 10."));
		}

		List<Map<String, String>> data = new ArrayList<>();
		for (int i = 0; i < n; i++) {
			data.add(Map.of("b64_json", IMAGE_BASE64));
		}
		return new Reply(200, json(Map.of("created", CREATED_UNIX_SECONDS, "data", data)));
	}

	/**
	 * Auto or a standard size, or a custom WIDTHxHEIGHT size: edges multiples of 16 and at most 3840 pixels,
	 * an aspect ratio from 1:3 to 3:1, and 655,360 to 8,294,400 pixels in total.
	 */
	private static boolean acceptedImageSize(String size) {
		if (STANDARD_IMAGE_SIZES.contains(size)) {
			return true;
		}
		Matcher matcher = CUSTOM_IMAGE_SIZE.matcher(size);
		if (!matcher.matches()) {
			return false;
		}
		long width = Long.parseLong(matcher.group(1));
		long height = Long.parseLong(matcher.group(2));
		long pixels = width * height;
		return width % 16 == 0 && height % 16 == 0 && width <= 3840 && height <= 3840
			&& width <= 3 * height && height <= 3 * width
			&& pixels >= 655_360 && pixels <= 8_294_400;
	}

	private static String error(String message) {
		return json(Map.of("error", Map.of("message", message)));
	}

	private static String json(Object value) {
		try {
			return JSON.writeValueAsString(value);
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}

	private static void write(HttpExchange exchange, Reply reply) throws IOException {
		byte[] bytes = reply.body().getBytes(StandardCharsets.UTF_8);
		exchange.getResponseHeaders().add("Content-Type", "application/json");
		exchange.sendResponseHeaders(reply.status(), bytes.length);
		try (OutputStream out = exchange.getResponseBody()) {
			out.write(bytes);
		}
	}

	private record Reply(int status, String body) {
	}
}
