package com.career.architect.service;

import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

@Component
public class GeminiClient {

    private static final String GEMINI_URL_TEMPLATE =
            "https://generativelanguage.googleapis.com/v1beta/models/%s:generateContent?key=%s";

    private final @Nullable String apiKey;
    private final String modelName;
    private final RestTemplate restTemplate;

    public GeminiClient(RestTemplateBuilder restTemplateBuilder,
                        @Nullable @org.springframework.beans.factory.annotation.Value("${gemini.api-key:}") String apiKey,
                        @org.springframework.beans.factory.annotation.Value("${gemini.model-name:gemini-1.5-flash}") String modelName) {
        this.apiKey = apiKey;
        this.modelName = modelName;
        this.restTemplate = restTemplateBuilder.build();
    }

    @SuppressWarnings("null")
    public Optional<String> generateText(String prompt) {
        final String apiKeyValue = apiKey;
        if (apiKeyValue == null || apiKeyValue.isBlank()) {
            return Optional.empty();
        }

        try {
            String nonNullApiKey = Objects.requireNonNull(apiKeyValue);
            String encodedKey = URLEncoder.encode(nonNullApiKey, StandardCharsets.UTF_8);
            String url = String.format(GEMINI_URL_TEMPLATE, modelName, encodedKey);
            Map<String, Object> requestBody = Map.of(
                    "contents", List.of(
                            Map.of("parts", List.of(Map.of("text", prompt)))
                    ),
                    "generationConfig", Map.of(
                            "temperature", 0.3,
                            "maxOutputTokens", 4096
                    )
            );
            Map<?, ?> response = (Map<?, ?>) restTemplate.postForObject(url, requestBody, Map.class);
            if (response == null) {
                return Optional.empty();
            }

            Object candidates = response.get("candidates");
            if (candidates instanceof List<?> list && !list.isEmpty()) {
                Object first = list.get(0);
                if (first instanceof Map<?, ?> firstMap) {
                    Object content = firstMap.get("content");
                    if (content instanceof Map<?, ?> contentMap) {
                        Object parts = contentMap.get("parts");
                        if (parts instanceof List<?> partsList && !partsList.isEmpty()) {
                            Object firstPart = partsList.get(0);
                            if (firstPart instanceof Map<?, ?> partMap) {
                                Object text = partMap.get("text");
                                if (text instanceof String textString && !textString.isBlank()) {
                                    return Optional.of(textString);
                                }
                            }
                        }
                    }
                }
            }

            return Optional.empty();
        } catch (RestClientException ex) {
            return Optional.empty();
        }
    }
}
