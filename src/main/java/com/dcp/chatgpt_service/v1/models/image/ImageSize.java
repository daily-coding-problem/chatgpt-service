package com.dcp.chatgpt_service.v1.models.image;

import lombok.Getter;

@Getter
public enum ImageSize {
	SMALL("256x256"),
	MEDIUM("512x512"),
	LARGE("1024x1024");

	private final String size;

	ImageSize(String size) {
		this.size = size;
	}

	/**
	 * The rule OpenAI states for its image models: a standard size, or a custom size whose edges are multiples of 16
	 * and at most 3840 pixels, with an aspect ratio from 1:3 to 3:1 and 655,360 to 8,294,400 pixels in total.
	 * Source: https://developers.openai.com/api/reference/resources/images/methods/generate
	 */
	public boolean acceptedByImageModel() {
		String[] edges = size.split("x");
		int width = Integer.parseInt(edges[0]);
		int height = Integer.parseInt(edges[1]);
		long pixels = (long) width * height;

		return width % 16 == 0 && height % 16 == 0 && width <= 3840 && height <= 3840
			&& width <= 3L * height && height <= 3L * width
			&& pixels >= 655_360 && pixels <= 8_294_400;
	}
}
