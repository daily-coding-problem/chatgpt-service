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

	/**
	 * Encoding turns a space into a plus. In a text with no field name, these are taken as typed, as in 2+2 and C++,
	 * because plain text is what curl -d sends. An encoded "Chapter 1 2" is the same bytes and keeps its pluses too.
	 */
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
	 *
	 * @param maxBytes the server's own limit for a form, which it applies only when it parses one; negative for none.
	 *                 A longer body gets the 400 that a form the server refused to parse ends in.
	 */
	static FormBody read(HttpServletRequest request, long maxBytes) throws IOException {
		Charset named = MediaType.parseMediaType(request.getContentType()).getCharset();
		Charset charset = named != null ? named : StandardCharsets.UTF_8;
		int most = maxBytes < 0 ? Integer.MAX_VALUE : (int) Math.min(maxBytes + 1, Integer.MAX_VALUE);
		byte[] bytes = request.getInputStream().readNBytes(most);
		if (maxBytes >= 0 && bytes.length > maxBytes) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The form is larger than " + maxBytes + " bytes.");
		}
		return new FormBody(new String(bytes, charset), charset);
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

	/** The named field, empty when it has no value, or null when the body lacks it or is a text that happens to contain & or =. */
	String field(String name) {
		// Otherwise the text "prompt" would be a prompt field with no value.
		if (!body.contains("=")) {
			return null;
		}
		String value = null;
		for (String part : body.split("&")) {
			String[] field = part.split("=", 2);
			if (part.startsWith("=") || !ENCODED.matcher(field[0]).matches()) {
				return null;
			}
			if (value == null && decode(field[0]).equals(name)) {
				value = field.length == 2 ? decode(field[1]) : "";
			}
		}
		return value;
	}

	private String decode(String text) {
		return ENCODED.matcher(text).matches() ? URLDecoder.decode(text, charset) : text;
	}
}
