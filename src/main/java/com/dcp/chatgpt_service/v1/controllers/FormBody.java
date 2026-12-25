package com.dcp.chatgpt_service.v1.controllers;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

/**
 * A body sent as application/x-www-form-urlencoded, holding named fields or only a text. curl -d and other clients
 * give plain text this type without encoding it, so a text is decoded only when it is encoded.
 */
final class FormBody {

	/**
	 * Only characters that form encoding produces, each percent sign leading two hex digits. The loop is possessive
	 * because a backtracking one overflows the stack on a long text.
	 */
	private static final Pattern ENCODED = Pattern.compile("(?:[\\w.~*!'()+-]|%\\p{XDigit}{2})*+");

	/** Encoding turns a space into a plus. In a text with no field name, these are taken as typed, as in 2+2 and C++. */
	private static final Pattern TYPED_PLUS = Pattern.compile("\\d\\+\\d|\\+\\+|^\\+|\\+$");

	private final String body;
	private final Charset charset;

	private FormBody(String body, Charset charset) {
		this.body = body;
		this.charset = charset;
	}

	/**
	 * Call this before anything asks the request for a parameter: the server then parses the body as a form, which
	 * uses it up and loses the text as it was sent. Spring's @RequestBody does so for this content type.
	 */
	static FormBody read(HttpServletRequest request) throws IOException {
		Charset named = MediaType.parseMediaType(request.getContentType()).getCharset();
		Charset charset = named != null ? named : StandardCharsets.UTF_8;
		return new FormBody(new String(request.getInputStream().readAllBytes(), charset), charset);
	}

	/** The named field, or the whole body when it is not a form with that field. */
	String text(String name) {
		String text = field(name);
		if (text == null) {
			boolean typedPlus = !body.contains("%") && TYPED_PLUS.matcher(body).find();
			text = typedPlus ? body : decode(body);
		}
		if (text.isEmpty()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The request has no " + name + ".");
		}
		return text;
	}

	/** The named field, or null when the body lacks it or is a text that happens to contain & or =. */
	String field(String name) {
		String value = null;
		for (String part : body.split("&")) {
			int equals = part.indexOf('=');
			if (equals < 1 || !ENCODED.matcher(part.substring(0, equals)).matches()) {
				return null;
			}
			if (value == null && part.substring(0, equals).equals(name)) {
				value = decode(part.substring(equals + 1));
			}
		}
		return value;
	}

	private String decode(String text) {
		return ENCODED.matcher(text).matches() ? URLDecoder.decode(text, charset) : text;
	}
}
