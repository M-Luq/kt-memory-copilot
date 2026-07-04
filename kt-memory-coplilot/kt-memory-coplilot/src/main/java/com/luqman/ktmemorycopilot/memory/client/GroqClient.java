package com.luqman.ktmemorycopilot.memory.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.luqman.ktmemorycopilot.memory.config.GroqProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

/**
 * Thin wrapper around Groq's free, OpenAI-compatible chat completions API.
 * <p>
 * This client's only job is to turn already-retrieved Cognee output (which can
 * be plain prose, a JSON array of insight objects, or a mix of both depending
 * on the search_type) into a single, clean, natural-language answer. Cognee
 * remains the source of truth for the actual memory/knowledge graph - Groq
 * never talks to Cognee or the database, it only ever sees text we hand it.
 * <p>
 * Every call degrades gracefully: if GROQ_API_KEY isn't set, or the Groq call
 * fails for any reason (rate limit, network, unexpected response shape), the
 * caller-supplied {@code fallback} text is returned instead of throwing, so a
 * Groq hiccup never breaks "Ask Memory" or "Explore Connections".
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class GroqClient {

    private final GroqProperties properties;
    private final ObjectMapper objectMapper;

    private RestClient client() {
        return RestClient.builder()
                .baseUrl(properties.getBaseUrl())
                .defaultHeader("Authorization", "Bearer " + properties.getApiKey())
                .build();
    }

    public String toNaturalLanguage(String systemPrompt, String userPrompt, String fallback) {
        if (properties.getApiKey() == null || properties.getApiKey().isBlank()) {
            log.warn("GROQ_API_KEY is not set - returning Cognee's raw output unformatted. " +
                    "Set GROQ_API_KEY in application.properties/.env to enable natural-language answers.");
            return fallback;
        }

        try {
            String response = client().post()
                    .uri("/chat/completions")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "model", properties.getModel(),
                            "temperature", 0.2,
                            "max_tokens", 600,
                            "messages", List.of(
                                    Map.of("role", "system", "content", systemPrompt),
                                    Map.of("role", "user", "content", userPrompt)
                            )
                    ))
                    .retrieve()
                    .body(String.class);

            JsonNode root = objectMapper.readTree(response);
            JsonNode contentNode = root.at("/choices/0/message/content");

            if (contentNode.isMissingNode() || contentNode.asText().isBlank()) {
                log.warn("Groq returned an unexpected response shape, falling back to raw Cognee " +
                        "output: {}", response);
                return fallback;
            }

            return contentNode.asText().trim();
        } catch (Exception e) {
            log.warn("Groq formatting call failed, falling back to raw Cognee output", e);
            return fallback;
        }
    }
}
