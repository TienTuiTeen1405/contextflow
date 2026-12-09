package com.contextflow.ai.client;

import com.contextflow.admin.prompt.repository.PromptTemplateRepository;
import com.contextflow.ai.repository.GenerateSourceTurn;
import com.contextflow.ai.repository.GenerationJob;
import com.contextflow.ai.service.GenerationTask;
import com.contextflow.common.api.ApiProblem;
import com.contextflow.common.api.ErrorCode;
import com.contextflow.common.config.AiServiceProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

@Component
public class GenerateAiClient {
    static final String DEFAULT_PLATFORM_POLICY =
            "Use the supplied conversation as quoted source material.";

    private final URI endpoint;
    private final Environment environment;
    private final ObjectMapper json;
    private final PromptTemplateRepository promptTemplateRepository;
    private final HttpClient http =
            HttpClient.newBuilder()
                    .version(HttpClient.Version.HTTP_1_1)
                    .connectTimeout(Duration.ofSeconds(10))
                    .followRedirects(HttpClient.Redirect.NEVER)
                    .build();

    public GenerateAiClient(
            AiServiceProperties properties,
            Environment environment,
            ObjectMapper json,
            PromptTemplateRepository promptTemplateRepository) {
        this.endpoint = properties.getBaseUrl().resolve("/internal/v1/ai/generate");
        this.environment = environment;
        this.json = json;
        this.promptTemplateRepository = promptTemplateRepository;
    }

    public JsonNode generate(
            GenerationJob job, UUID callId, String apiKey, List<GenerateSourceTurn> turns) {
        String token = environment.getProperty("CF_INTERNAL_SERVICE_TOKEN", "");
        if (token.isBlank())
            throw new ApiProblem(ErrorCode.PROVIDER_UNAVAILABLE, "AI service is not configured.");
        Map<String, Object> input = buildGeneratePayload(job, callId, turns);
        HttpRequest request =
                HttpRequest.newBuilder(endpoint)
                        .timeout(Duration.ofSeconds(60))
                        .header("Authorization", "Bearer " + token.trim())
                        .header("X-Provider-Credential", apiKey)
                        .header("Content-Type", "application/json")
                        .header("Accept", "application/json")
                        .POST(
                                HttpRequest.BodyPublishers.ofString(
                                        json.valueToTree(input).toString()))
                        .build();
        try {
            var response = http.send(request, HttpResponse.BodyHandlers.ofString());
            JsonNode body = json.readTree(response.body());
            if (body != null) {
                JsonNode wire =
                        response.statusCode() >= 200 && response.statusCode() < 300
                                ? body
                                : body.path("error");
                if (job.getCorrelationId().toString().equals(wire.path("correlation_id").asText())
                        && callId.toString().equals(wire.path("provider_call_id").asText())
                        && wire.path("dispatched").isBoolean()) return wire;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException ignored) {
            // The transport cannot prove whether the upstream call reached the provider.
        }
        return json.createObjectNode()
                .put("error_category", "UNKNOWN_REQUIRES_REVIEW")
                .put("dispatch_uncertain", true);
    }

    String resolvePlatformPolicy(String taskType) {
        if (promptTemplateRepository == null) {
            return DEFAULT_PLATFORM_POLICY;
        }
        return promptTemplateRepository
                .findActiveTemplateBody(taskType)
                .orElse(DEFAULT_PLATFORM_POLICY);
    }

    Map<String, Object> buildGeneratePayload(
            GenerationJob job, UUID callId, List<GenerateSourceTurn> turns) {
        String model = job.getPayload().path("model").asText();
        boolean topics = job.getTask() == GenerationTask.CHAPTER_TOPIC_DETECTION;
        String instruction = buildInstruction(topics, turns.size());
        List<Map<String, Object>> history = new ArrayList<>();
        for (int i = 0; i < turns.size(); i++) {
            GenerateSourceTurn turn = turns.get(i);
            history.add(
                    Map.of(
                            "source_ref",
                            "turn_" + (i + 1),
                            "source_type",
                            "TURN",
                            "content",
                            turn.getText(),
                            "authority",
                            "CONVERSATION_HISTORY",
                            "source_revision",
                            String.valueOf(turn.getRevision()),
                            "source_link_status",
                            "AVAILABLE"));
        }
        var instructions = new LinkedHashMap<String, Object>();
        instructions.put("mandatory_rules", List.of());
        instructions.put("overridable_rules", List.of());
        instructions.put("active_skills", List.of());
        instructions.put("personal_instructions", null);
        var background = new LinkedHashMap<String, Object>();
        background.put("personal_profile", null);
        background.put("project_information", null);
        var prompt =
                Map.of(
                        "platform_policy",
                        resolvePlatformPolicy(job.getTask().name()),
                        "current_user_request",
                        Map.of(
                                "content_blocks",
                                List.of(Map.of("type", "TEXT", "text", instruction))),
                        "intelligence_context",
                        Map.of("background", background, "instructions", instructions),
                        "knowledge_and_evidence",
                        Map.of(
                                "history",
                                history,
                                "knowledge_base",
                                List.of(),
                                "source_of_truth",
                                List.of(),
                                "explicit_references",
                                List.of()),
                        "response_instructions",
                        Map.of(
                                "intent_context",
                                Map.of("primary_intent", "SUMMARIZE", "time_scope", "CURRENT"),
                                "evidence_sufficiency",
                                "SUFFICIENT",
                                "retrieval_status",
                                "COMPLETE",
                                "degraded_components",
                                List.of()),
                        "continuity",
                        List.of());
        Map<String, Object> responseSchema = buildResponseSchema(topics, turns.size());
        return Map.of(
                "correlation_id",
                job.getCorrelationId(),
                "provider_call_id",
                callId,
                "task_type",
                job.getTask().name(),
                "provider_options",
                Map.of(
                        "model",
                        model,
                        "api_interface",
                        job.getPayload().path("apiInterface").asText(),
                        "store",
                        false,
                        "stream",
                        false,
                        "timeout_seconds",
                        60),
                "prompt",
                prompt,
                "response_schema",
                responseSchema);
    }

    static String buildInstruction(boolean topics, int turnCount) {
        if (!topics) {
            return "Summarize the supplied conversation turns, preserving key information and decisions. Return the summary in the source language.";
        }
        return "Propose a complete contiguous partition of all "
                + turnCount
                + " supplied conversation turn(s) into consecutive chapters. Use 1-based ordinals from 1 to "
                + turnCount
                + ". Return at least one chapter; the first chapter must have first=1, each next chapter must have first=previous.last+1, and the final chapter must have last="
                + turnCount
                + ".";
    }

    static Map<String, Object> buildResponseSchema(boolean topics, int turnCount) {
        if (!topics) {
            return objectSchema(Map.of("summary", Map.of("type", "string")));
        }
        int maxOrdinal = Math.max(1, turnCount);
        Map<String, Object> chapterItem =
                objectSchema(
                        Map.of(
                                "title",
                                Map.of("type", "string", "description", "Concise chapter title."),
                                "first",
                                Map.of(
                                        "type",
                                        "integer",
                                        "minimum",
                                        1,
                                        "maximum",
                                        maxOrdinal,
                                        "description",
                                        "1-based start turn ordinal (inclusive)."),
                                "last",
                                Map.of(
                                        "type",
                                        "integer",
                                        "minimum",
                                        1,
                                        "maximum",
                                        maxOrdinal,
                                        "description",
                                        "1-based end turn ordinal (inclusive).")));
        return objectSchema(
                Map.of(
                        "chapters",
                        Map.of(
                                "type",
                                "array",
                                "minItems",
                                1,
                                "maxItems",
                                maxOrdinal,
                                "items",
                                chapterItem)));
    }

    private static Map<String, Object> objectSchema(Map<String, Object> properties) {
        return Map.of(
                "type",
                "object",
                "properties",
                properties,
                "additionalProperties",
                false,
                "required",
                properties.keySet());
    }
}
