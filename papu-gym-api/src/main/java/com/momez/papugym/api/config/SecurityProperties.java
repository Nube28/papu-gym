package com.momez.papugym.api.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.security")
public record SecurityProperties(
        String apiKey,
        boolean swaggerPublic
) {
}
