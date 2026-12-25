package com.dcp.chatgpt_service.v1.exceptions;

/** A setting the caller gave that the service cannot honor, refused before any call to OpenAI. */
public class UnsupportedSettingException extends ChatGPTException {
	public UnsupportedSettingException(String message) {
		super(message);
	}
}
