package com.dcp.chatgpt_service.v1.models.chat;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

/**
 * OpenAI expects lower-case roles on the wire; the enum name is upper case, so the JSON value is set explicitly.
 * Reading accepts either case, so requests from callers that send the enum name keep working.
 */
@Getter
public enum ChatRole {
	SYSTEM("system"),
	USER("user"),
	ASSISTANT("assistant");

	private final String role;

	ChatRole(String role) {
		this.role = role;
	}

	@JsonValue
	public String getRole() {
		return role;
	}

	@JsonCreator
	public static ChatRole fromRole(String role) {
		for (ChatRole chatRole : values()) {
			if (chatRole.role.equalsIgnoreCase(role) || chatRole.name().equalsIgnoreCase(role)) {
				return chatRole;
			}
		}
		throw new IllegalArgumentException("Unknown chat role: " + role);
	}
}
