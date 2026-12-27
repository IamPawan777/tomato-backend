package com.tomato.tomato_backend.support;

import java.util.List;
import java.util.Map;

import tools.jackson.databind.JsonNode;

public interface LlmClient {

    boolean isConfigured();

    /** Returns the model's reply message, which holds either text or tool calls. */
    JsonNode chat(List<Object> messages, List<Map<String, Object>> tools, String toolChoice);
}
