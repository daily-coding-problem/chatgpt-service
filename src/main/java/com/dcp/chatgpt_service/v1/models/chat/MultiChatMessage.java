package com.dcp.chatgpt_service.v1.models.chat;

import com.fasterxml.jackson.annotation.JsonAnyGetter;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MultiChatMessage {
	/** Where a reply puts what the tools, functions, audio and response_format settings ask for. */
	private static final Set<String> REPLY_FIELDS = Set.of("audio", "function_call", "refusal", "tool_calls");

	private ChatRole role;
	private String content;
	private final Map<String, Object> replyFields = new LinkedHashMap<>();

	@JsonAnyGetter
	public Map<String, Object> getReplyFields() {
		return replyFields;
	}

	@JsonAnySetter
	public void setReplyField(String name, Object value) {
		if (REPLY_FIELDS.contains(name) && value != null) {
			replyFields.put(name, value);
		}
	}
}
