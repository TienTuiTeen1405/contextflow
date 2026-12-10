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

    public JsonNode generateSotDistillation(
            UUID correlationId,
            UUID callId,
            String apiKey,
            String model,
            String apiInterface,
            String turnText,
            List<Map<String, Object>> activeSotSources) {
        Map<String, Object> input =
                buildSotDistillationPayload(
                        correlationId, callId, model, apiInterface, turnText, activeSotSources);
        return postGenerate(correlationId, callId, apiKey, input);
    }

    public JsonNode generateTitleSuggestion(
            UUID correlationId,
            UUID callId,
            String apiKey,
            String model,
            String apiInterface,
            String turnText) {
        Map<String, Object> input =
                buildTitleSuggestionPayload(correlationId, callId, model, apiInterface, turnText);
        return postGenerate(correlationId, callId, apiKey, input);
    }

    private JsonNode postGenerate(
            UUID correlationId, UUID callId, String apiKey, Map<String, Object> input) {
        String token = environment.getProperty("CF_INTERNAL_SERVICE_TOKEN", "");
        if (token.isBlank()) {
            throw new ApiProblem(ErrorCode.PROVIDER_UNAVAILABLE, "AI service is not configured.");
        }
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
                if (correlationId.toString().equals(wire.path("correlation_id").asText())
                        && callId.toString().equals(wire.path("provider_call_id").asText())
                        && wire.path("dispatched").isBoolean()) {
                    return wire;
                }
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

    private Map<String, Object> buildSotDistillationPayload(
            UUID correlationId,
            UUID callId,
            String model,
            String apiInterface,
            String turnText,
            List<Map<String, Object>> activeSotSources) {
        String instruction =
                "Analyze the supplied conversation turn (turn_1) against existing source_of_truth "
                        + "entries (sot_1, ...). Set has_decision=true ONLY when the user "
                        + "explicitly confirms, locks, or changes a concrete project-level "
                        + "technical, architectural, or business decision. Set has_decision=false "
                        + "and action='NONE' for questions, greetings, open brainstorming, or if "
                        + "an existing source_of_truth already captures the exact same decision. "
                        + "If revising or replacing an existing source_of_truth entry, set "
                        + "action='SUPERSEDE' and target_decision_ref to its exact source_ref "
                        + "(e.g. 'sot_1'). Otherwise set action='CREATE' and "
                        + "target_decision_ref=''. Write all fields in the same language as the "
                        + "conversation with crisp, clean ADR/specification style: title = concise "
                        + "noun phrase (max 60 chars, never a question or raw chat sentence); "
                        + "scope_description = concise scope (max 50 chars, e.g. 'Backend / "
                        + "Database' or 'Toàn dự án'); decision_content = 1-2 concise "
                        + "authoritative declarative sentences stating ONLY the final decision "
                        + "(NEVER include conversation dialogue, timestamps, greetings, or phrases "
                        + "like 'Dựa trên trao đổi...' or 'Người dùng hỏi...'); rationale = 1 "
                        + "concise sentence stating the reason (NEVER quote the user's raw "
                        + "question). Additionally, distill the turn into a concise Project "
                        + "Knowledge Base entry (kb_title and kb_summary) in the same language as "
                        + "the conversation: kb_title = crisp topic title (max 60 chars, e.g. "
                        + "'Thiết kế cơ sở dữ liệu MySQL', NEVER 'Turn #...' or a raw question); "
                        + "kb_summary = concise, clean knowledge summary (1-3 crisp sentences or "
                        + "short bullets preserving concrete facts, decisions, entities, and "
                        + "technical details; NEVER include 'User:', 'Assistant:', greetings, or "
                        + "filler dialogue). Leave kb_title and kb_summary empty ONLY if the turn "
                        + "is purely trivial chitchat with zero project information. "
                        + "Also set suggested_title: a crisp ChatGPT-style short topic title "
                        + "(3-6 words, max 45 chars, same language as the conversation, e.g. "
                        + "'Thiết kế Database PostgreSQL', NEVER 'Main 1', 'Turn #1', or a full "
                        + "question/greeting; leave empty ONLY for pure greetings/trivial chitchat).";

        List<Map<String, Object>> history =
                List.of(
                        Map.of(
                                "source_ref",
                                "turn_1",
                                "source_type",
                                "MAIN_TURN",
                                "content",
                                turnText,
                                "authority",
                                "CONVERSATION_HISTORY",
                                "source_revision",
                                "1",
                                "source_link_status",
                                "AVAILABLE"));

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
                        resolvePlatformPolicy(GenerationTask.MAIN_STAGE_CONDENSATION.name()),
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
                                activeSotSources != null ? activeSotSources : List.of(),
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

        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("has_decision", Map.of("type", "boolean"));
        properties.put(
                "action", Map.of("type", "string", "enum", List.of("NONE", "CREATE", "SUPERSEDE")));
        properties.put("target_decision_ref", Map.of("type", "string"));
        properties.put("title", Map.of("type", "string"));
        properties.put("scope_description", Map.of("type", "string"));
        properties.put("decision_content", Map.of("type", "string"));
        properties.put("rationale", Map.of("type", "string"));
        properties.put("kb_title", Map.of("type", "string"));
        properties.put("kb_summary", Map.of("type", "string"));
        properties.put("suggested_title", Map.of("type", "string"));

        return Map.of(
                "correlation_id",
                correlationId,
                "provider_call_id",
                callId,
                "task_type",
                GenerationTask.MAIN_STAGE_CONDENSATION.name(),
                "provider_options",
                Map.of(
                        "model",
                        model,
                        "api_interface",
                        apiInterface,
                        "store",
                        false,
                        "stream",
                        false,
                        "timeout_seconds",
                        60),
                "prompt",
                prompt,
                "response_schema",
                objectSchema(properties));
    }

    private Map<String, Object> buildTitleSuggestionPayload(
            UUID correlationId, UUID callId, String model, String apiInterface, String turnText) {
        String instruction =
                "Generate a crisp ChatGPT-style short topic title (3-6 words, max 45 chars) "
                        + "for this sub-branch discussion (turn_1) in the same language as the "
                        + "conversation (e.g. 'So sánh Redis và Memcached'). Never output 'Main 1', "
                        + "'Nhánh phụ', 'Turn #1', or a full question/greeting. Leave "
                        + "suggested_title empty ONLY if the turn is purely trivial chitchat.";

        List<Map<String, Object>> history =
                List.of(
                        Map.of(
                                "source_ref",
                                "turn_1",
                                "source_type",
                                "SUB_BRANCH_TURN",
                                "content",
                                turnText,
                                "authority",
                                "CONVERSATION_HISTORY",
                                "source_revision",
                                "1",
                                "source_link_status",
                                "AVAILABLE"));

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
                        resolvePlatformPolicy(GenerationTask.MAIN_STAGE_CONDENSATION.name()),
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

        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("suggested_title", Map.of("type", "string"));

        return Map.of(
                "correlation_id",
                correlationId,
                "provider_call_id",
                callId,
                "task_type",
                GenerationTask.MAIN_STAGE_CONDENSATION.name(),
                "provider_options",
                Map.of(
                        "model",
                        model,
                        "api_interface",
                        apiInterface,
                        "store",
                        false,
                        "stream",
                        false,
                        "timeout_seconds",
                        30),
                "prompt",
                prompt,
                "response_schema",
                objectSchema(properties));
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
