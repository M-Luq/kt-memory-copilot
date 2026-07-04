package com.luqman.ktmemorycopilot.memory.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "cognee")
public class CogneeProperties {

    private String baseUrl;
    private String apiKey;
    private String tenantId;
}