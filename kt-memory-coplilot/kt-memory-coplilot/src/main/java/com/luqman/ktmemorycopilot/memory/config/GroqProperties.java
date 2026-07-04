package com.luqman.ktmemorycopilot.memory.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Configuration for Groq's OpenAI-compatible chat completions API
 * (https://console.groq.com/docs/api-reference#chat-create).
 * <p>
 * Groq is used ONLY to turn Cognee's raw recall/insights output into a clean,
 * natural-language answer - it never touches the database or Cognee directly,
 * and every call degrades gracefully (falls back to Cognee's raw text) if no
 * key is configured. See application.properties for where to get a free key.
 */
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "groq")
public class GroqProperties {

    private String baseUrl;
    private String apiKey;
    private String model;
}
