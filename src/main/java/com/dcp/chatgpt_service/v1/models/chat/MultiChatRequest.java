package com.dcp.chatgpt_service.v1.models.chat;

import com.fasterxml.jackson.annotation.JsonAnyGetter;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * MultiChatRequest is used to construct request body.
 * For descriptions of all fields, please refer to <a href="https://platform.openai.com/docs/api-reference/chat/create">Create chat completion</a>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class MultiChatRequest {
	/**
	 * The chat completion settings that have no field of their own here, sent as the caller gave them. Names outside
	 * this list are not sent, because OpenAI rejects a request with an argument it does not know.
	 * Source: https://developers.openai.com/api/reference/resources/chat/subresources/completions/methods/create
	 */
	private static final Set<String> OTHER_SETTINGS = Set.of("audio", "function_call", "functions", "logprobs", "metadata",
		"modalities", "moderation", "parallel_tool_calls", "prediction", "prompt_cache_key", "prompt_cache_options",
		"prompt_cache_retention", "response_format", "safety_identifier", "seed", "service_tier", "store",
		"stream_options", "tool_choice", "tools", "top_logprobs", "verbosity", "web_search_options");

	private String model;

	private List<MultiChatMessage> messages;

	/**
	 * The maximum number of tokens to generate, including reasoning tokens, sent as max_completion_tokens.
	 * OpenAI deprecates max_tokens, and some reasoning models reject it.
	 */
	@JsonProperty("max_completion_tokens")
	private Integer maxTokens;

	/** Callers may still give the older name, max_tokens. It is only read: the limit always goes out under the new name. */
	@JsonProperty(value = "max_tokens", access = JsonProperty.Access.WRITE_ONLY)
	private Integer legacyMaxTokens;

	private Double temperature;

	@JsonProperty("top_p")
	private Double topP;

	private Integer n;

	private Boolean stream;

	/** A string or an array of strings. */
	private Object stop;

	@JsonProperty("presence_penalty")
	private Double presencePenalty;

	@JsonProperty("frequency_penalty")
	private Double frequencyPenalty;

	@JsonProperty("logit_bias")
	private Map<String, Integer> logitBias;

	private String user;

	/**
	 * How much the model reasons before answering, sent as reasoning_effort. "none" is the lowest value
	 * gpt-5.6-terra accepts, and leaves the whole output limit for the reply.
	 */
	@JsonProperty("reasoning_effort")
	private String reasoningEffort;

	private final Map<String, Object> otherSettings = new LinkedHashMap<>();

	public Integer getMaxTokens() {
		return maxTokens != null ? maxTokens : legacyMaxTokens;
	}

	@JsonAnyGetter
	public Map<String, Object> getOtherSettings() {
		return otherSettings;
	}

	@JsonAnySetter
	public void setOtherSetting(String name, Object value) {
		if (OTHER_SETTINGS.contains(name) && value != null) {
			otherSettings.put(name, value);
		}
	}

	public MultiChatRequest(String model, List<MultiChatMessage> messages, Integer maxTokens, Double temperature, Double topP) {
		this.model = model;
		this.messages = messages;
		this.maxTokens = maxTokens;
		this.temperature = temperature;
		this.topP = topP;
	}
}
