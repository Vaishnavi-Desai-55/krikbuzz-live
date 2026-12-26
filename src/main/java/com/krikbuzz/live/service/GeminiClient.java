
package com.krikbuzz.live.service;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
public class GeminiClient {

    private static final Logger log =
            LoggerFactory.getLogger(GeminiClient.class);

    public static class AiException extends RuntimeException {
        public AiException(String message) {
            super(message);
        }
    }

    public static class SafetyBlockedException extends AiException {
        public SafetyBlockedException() {
            super("Blocked by Gemini safety filter");
        }
    }

    private final RestClient http;
    private final JsonMapper json;
    private final String apiKey;
    private final String model;

    public GeminiClient(
            JsonMapper json,
            @Value("${app.gemini.api-key}") String apiKey,
            @Value("${app.gemini.model}") String model,
            @Value("${app.gemini.timeout-ms}") long timeoutMs) {

        var factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder()
                        .connectTimeout(Duration.ofSeconds(3))
                        .build());

        factory.setReadTimeout(Duration.ofMillis(timeoutMs));

        this.http = RestClient.builder()
                .requestFactory(factory)
                .baseUrl("https://generativelanguage.googleapis.com/v1beta")
                .build();

        this.json = json;
        this.apiKey = apiKey;
        this.model = model;
    }

    public boolean enabled() {
        return !apiKey.isBlank();
    }

    public String generate(String system, String user) {

        if (!enabled()) {
            throw new AiException("Gemini API key is not set");
        }

        var body = Map.of(
                "systemInstruction",
                Map.of("parts", List.of(Map.of("text", system))),
                "contents",
                List.of(Map.of(
                        "role", "user",
                        "parts", List.of(Map.of("text", user))
                ))
        );

        try {
            String raw = http.post()
                    .uri("/models/{model}:generateContent", model)
                    .header("x-goog-api-key", apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(String.class);

            JsonNode root = json.readTree(raw);

            if (!root.path("promptFeedback")
                    .path("blockReason").isMissingNode()) {
                throw new SafetyBlockedException();
            }

            StringBuilder response = new StringBuilder();

            for (JsonNode part : root.path("candidates")
                    .path(0).path("content").path("parts")) {

                if (!part.path("thought").asBoolean(false)) {
                    response.append(
                            part.path("text").asString(""));
                }
            }

            if (response.isEmpty()) {
                throw new AiException("Empty Gemini response");
            }

            return response.toString().trim();

        } catch (AiException e) {
            throw e;

        } catch (RestClientResponseException e) {

            int status = e.getStatusCode().value();

            log.error("Gemini API returned HTTP status: {}", status);

            throw new AiException("Gemini HTTP " + status);

        }  catch (RuntimeException e) {

    Throwable cause = e;
    while (cause.getCause() != null
            && cause.getCause() != cause) {
        cause = cause.getCause();
    }

    log.error("Gemini request failed: {}: {}",
            cause.getClass().getSimpleName(),
            cause.getMessage());

    throw new AiException(
            "Gemini is temporarily unavailable. Please try again.");
    }
    
}
}
