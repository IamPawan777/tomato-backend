package com.tomato.tomato_backend.support;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import tools.jackson.databind.JsonNode;

/** Works with Groq, and with any other provider that speaks the OpenAI chat format. */
@Component
public class OpenAiCompatibleLlmClient implements LlmClient {

    private final RestClient http;
    private final String apiKey;
    private final String model;

    public OpenAiCompatibleLlmClient(@Value("${app.llm.base-url}") String baseUrl,
            @Value("${app.llm.api-key}") String apiKey, @Value("${app.llm.model}") String model) {
        var factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build());
        factory.setReadTimeout(Duration.ofSeconds(10));
        this.http = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
        this.apiKey = apiKey.trim();
        this.model = model;
    }

    @Override
    public boolean isConfigured() {
        return !apiKey.isEmpty();
    }

    @Override
    public JsonNode chat(List<Object> messages, List<Map<String, Object>> tools, String toolChoice) {
        JsonNode response = http.post()
                .uri("/chat/completions")
                .header("Authorization", "Bearer " + apiKey)
                .body(Map.of("model", model, "temperature", 0, "messages", messages,
                        "tools", tools, "tool_choice", toolChoice))
                .retrieve()
                .body(JsonNode.class);
        return response.path("choices").path(0).path("message");
    }
}
