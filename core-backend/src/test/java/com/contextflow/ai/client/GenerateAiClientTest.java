package com.contextflow.ai.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.contextflow.admin.prompt.repository.PromptTemplateRepository;
import com.contextflow.ai.repository.GenerateSourceTurn;
import com.contextflow.ai.repository.GenerationJob;
import com.contextflow.ai.service.GenerationTask;
import com.contextflow.common.config.AiServiceProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.util.ReflectionTestUtils;

class GenerateAiClientTest {
    @Test
    void configuresHttp11ForGenerateRequests() {
        var properties = new AiServiceProperties();
        properties.setBaseUrl(URI.create("http://localhost:8000"));
        var client =
                new GenerateAiClient(properties, new MockEnvironment(), new ObjectMapper(), null);

        try (var http = (HttpClient) ReflectionTestUtils.getField(client, "http")) {
            assertEquals(HttpClient.Version.HTTP_1_1, http.version());
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void usesActivePromptTemplateBodyInPlatformPolicyAndFallsBackToDefault() {
        var properties = new AiServiceProperties();
        properties.setBaseUrl(URI.create("http://localhost:8000"));
        var json = new ObjectMapper();
        PromptTemplateRepository promptRepo = mock(PromptTemplateRepository.class);
        when(promptRepo.findActiveTemplateBody("MAIN_STAGE_CONDENSATION"))
                .thenReturn(Optional.of("Custom active condensation policy."));
        when(promptRepo.findActiveTemplateBody("CHAPTER_TOPIC_DETECTION"))
                .thenReturn(Optional.empty());

        var client = new GenerateAiClient(properties, new MockEnvironment(), json, promptRepo);

        var condensationJob =
                GenerationJob.builder()
                        .task(GenerationTask.MAIN_STAGE_CONDENSATION)
                        .correlationId(UUID.randomUUID())
                        .payload(
                                json.createObjectNode()
                                        .put("model", "gemini-3.8-flash")
                                        .put("apiInterface", "INTERACTIONS"))
                        .build();
        var turns = List.of(new GenerateSourceTurn(UUID.randomUUID(), 1, 1, "Turn text"));

        Map<String, Object> activePayload =
                client.buildGeneratePayload(condensationJob, UUID.randomUUID(), turns);
        Map<String, Object> activePrompt = (Map<String, Object>) activePayload.get("prompt");
        assertEquals("Custom active condensation policy.", activePrompt.get("platform_policy"));
        assertNotEquals(
                GenerateAiClient.DEFAULT_PLATFORM_POLICY, activePrompt.get("platform_policy"));

        var topicJob =
                GenerationJob.builder()
                        .task(GenerationTask.CHAPTER_TOPIC_DETECTION)
                        .correlationId(UUID.randomUUID())
                        .payload(
                                json.createObjectNode()
                                        .put("model", "gemini-3.8-flash")
                                        .put("apiInterface", "INTERACTIONS"))
                        .build();
        Map<String, Object> fallbackPayload =
                client.buildGeneratePayload(topicJob, UUID.randomUUID(), turns);
        Map<String, Object> fallbackPrompt = (Map<String, Object>) fallbackPayload.get("prompt");
        assertEquals(
                GenerateAiClient.DEFAULT_PLATFORM_POLICY, fallbackPrompt.get("platform_policy"));
    }
}
