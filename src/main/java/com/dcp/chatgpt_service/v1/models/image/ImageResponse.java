package com.dcp.chatgpt_service.v1.models.image;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ImageResponse {
	private Instant created;

	private List<ImageData> data;
}
