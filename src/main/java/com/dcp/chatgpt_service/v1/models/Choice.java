package com.dcp.chatgpt_service.v1.models;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
public class Choice {
	private String text;
	private Integer index;
	/** As chat completions returns it. */
	private Object logprobs;

	@JsonProperty("finish_reason")
	private String finishReason;
}
