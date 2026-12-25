package com.dcp.chatgpt_service.v1.models.chat;

import com.fasterxml.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Chat roles go out lower-case and lower-case replies read back, as OpenAI's chat API expects. */
public class ChatRoleTest {

	private final JsonMapper json = JsonMapper.builder().findAndAddModules().build();

	@Test
	public void writesRoleInLowercase() throws Exception {
		assertEquals("\"user\"", json.writeValueAsString(ChatRole.USER));
	}

	@Test
	public void readsLowercaseRole() throws Exception {
		assertEquals(ChatRole.ASSISTANT, json.readValue("\"assistant\"", ChatRole.class));
	}

	@Test
	public void readsUppercaseEnumNameForCallersThatSendIt() throws Exception {
		assertEquals(ChatRole.SYSTEM, json.readValue("\"SYSTEM\"", ChatRole.class));
	}
}
