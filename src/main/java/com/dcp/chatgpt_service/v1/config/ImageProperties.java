package com.dcp.chatgpt_service.v1.config;

import com.dcp.chatgpt_service.v1.models.Models;
import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
public class ImageProperties {

	private String url = "https://api.openai.com/v1/images/generations";

	private String model = Models.IMAGE.getModel();

}
