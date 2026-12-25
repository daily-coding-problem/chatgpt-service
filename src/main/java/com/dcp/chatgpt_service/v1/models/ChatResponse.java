package com.dcp.chatgpt_service.v1.models;

import lombok.Data;

import java.util.List;

@Data
public class ChatResponse {
	private String id;
	private String object;
	/** Unix time in seconds, as OpenAI sends it. */
	private Long created;
	private String model;
	private List<Choice> choices;
	private Usage usage;
}
