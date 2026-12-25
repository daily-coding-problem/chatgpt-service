package com.dcp.chatgpt_service.v1.models;

import lombok.Getter;

/**
 * Default model names. Each replaces a model OpenAI has scheduled for shutdown:
 * CHAT replaces gpt-3.5-turbo-instruct (shutdown Sep 28, 2026; replacement gpt-5.6-terra),
 * IMAGE replaces dall-e-2 (shutdown May 12, 2026) and gpt-image-1 (shutdown Oct 23, 2026).
 * Source: https://developers.openai.com/api/docs/deprecations
 */
@Getter
public enum Models {
	CHAT("gpt-5.6-terra"),
	IMAGE("gpt-image-2.6-flare");

	private final String model;

	Models(String model) {
		this.model = model;
	}
}
