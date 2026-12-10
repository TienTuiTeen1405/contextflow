package com.contextflow.ai.service;

import com.contextflow.ai.client.GenerateAiClient;
import com.contextflow.ai.repository.*;
import com.contextflow.ai.usage.GenerationCallAccounting;
import com.contextflow.common.api.*;
import com.contextflow.conversation.service.ChapterService;
import com.contextflow.conversation.service.ConversationScope;
import com.contextflow.credential.service.PlatformJobCredential;
import com.contextflow.identity.UserIdentity;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Slf4j
@Service
@RequiredArgsConstructor
public class WorkspaceGenerationWorker {
    private final GenerationJobRepository jobs;
    private final GenerationSourceService sources;
    private final ConversationScope scope;
    private final ChapterService chapters;
    private final TransactionTemplate transactions;
    private final PlatformJobCredential credentials;
    private final GenerateAiClient ai;
    private final GenerationCallAccounting usage;
    private final ObjectMapper json;

    public boolean runNext() {
        var next = transactions.execute(status -> jobs.claim());
        if (next == null || next.isEmpty()) return false;
        GenerationJob job = next.get();
        var previous = SecurityContextHolder.getContext();
        var actor = SecurityContextHolder.createEmptyContext();
        actor.setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        (UserIdentity) job::getUserId, null, List.of()));
        SecurityContextHolder.setContext(actor);
        try {
            run(job);
        } catch (ApiProblem e) {
            log.warn(
                    "Generation job failed jobId={} task={} code={}",
                    job.getId(),
                    job.getTask(),
                    e.code().name());
            jobs.fail(job, e.code().name());
        } catch (RuntimeException e) {
            log.warn(
                    "Generation job failed jobId={} task={} exc={}",
                    job.getId(),
                    job.getTask(),
                    e.getClass().getSimpleName());
            jobs.fail(job, ErrorCode.PROVIDER_UNAVAILABLE.name());
        } finally {
            SecurityContextHolder.setContext(previous);
        }
        return true;
    }

    private void run(GenerationJob job) {
        var data = job.getPayload();
        UUID conversation = UUID.fromString(data.path("conversationId").asText());
        UUID stage = UUID.fromString(data.path("stageId").asText());
        List<UUID> selected =
                job.getTask() == GenerationTask.SUB_BRANCH_CHERRY_PICK_CONDENSE
                        ? json.convertValue(data.get("turnIds"), new TypeReference<List<UUID>>() {})
                        : null;
        var snapshot = transactions.execute(tx -> revalidate(job, conversation, stage, selected));
        UUID credential = UUID.fromString(data.path("credentialId").asText());
        var key =
                credentials.resolve(
                        job.getUserId(), credential, data.path("credentialVersion").asLong());
        UUID call = UUID.randomUUID();
        Instant start = Instant.now();
        JsonNode response = ai.generate(job, call, key.getApiKey(), snapshot.getTurns());
        String failure = error(response);
        if (failure != null) {
            usage.finish(job, call, key, start, response, failure);
            jobs.fail(job, failure);
            return;
        }
        try {
            transactions.executeWithoutResult(tx -> {
                var current = revalidate(job, conversation, stage, selected);
                var confirmedKey = credentials.preflight(job.getUserId());
                if (!credential.equals(confirmedKey.getId())
                        || confirmedKey.getCredentialVersion() != key.getCredentialVersion())
                    throw new ApiProblem(
                            ErrorCode.PLATFORM_CREDENTIAL_UNAVAILABLE,
                            "Platform credential changed.");
                complete(job, current, response, conversation);
                usage.finish(job, call, key, start, response, null);
            });
        } catch (RuntimeException e) {
            String code =
                    e instanceof ApiProblem p
                            ? p.code().name()
                            : ErrorCode.PROVIDER_UNAVAILABLE.name();
            usage.finish(job, call, key, start, response, code);
            throw e;
        }
    }

    private GenerationSourceService.Sources revalidate(
            GenerationJob job, UUID conversation, UUID stage, List<UUID> selected) {
        scope.requireConversation(job.getProjectId(), conversation, true);
        var locked = jobs.find(job.getProjectId(), job.getId(), true);
        if (!"PROCESSING".equals(locked.getStatus())
                || !job.getWorkerToken().equals(locked.getWorkerToken()))
            throw GenerationSourceService.stale();
        return sources.snapshot(
                job.getProjectId(),
                conversation,
                stage,
                job.getTargetId(),
                job.getTask(),
                selected,
                job.getFingerprint());
    }

    private void complete(
            GenerationJob job,
            GenerationSourceService.Sources sources,
            JsonNode response,
            UUID conversation) {
        JsonNode parsed = response.path("parsed_json");
        JsonNode steps = response.path("native_output_steps");
        if (!parsed.isObject() || !steps.isArray()) throw invalidResult();
        var data = job.getPayload();
        if (job.getTask() == GenerationTask.CHAPTER_TOPIC_DETECTION) {
            var proposals = parsed.path("chapters");
            if (!proposals.isArray() || proposals.isEmpty()) {
                log.warn(
                        "Invalid CHAPTER_TOPIC_DETECTION result: proposals empty or non-array (turnCount={})",
                        sources.getTurns().size());
                throw invalidResult();
            }
            int next = 1;
            var suggestions = json.createArrayNode();
            for (JsonNode item : proposals) {
                String title = item.path("title").asText("");
                int first = item.path("first").asInt(-1), last = item.path("last").asInt(-1);
                if (title.isBlank()
                        || !item.path("first").isIntegralNumber()
                        || !item.path("last").isIntegralNumber()
                        || first != next
                        || last < first
                        || last > sources.getTurns().size()) {
                    log.warn(
                            "Invalid CHAPTER_TOPIC_DETECTION range: first={} last={} expectedNext={} turnCount={} blankTitle={}",
                            first,
                            last,
                            next,
                            sources.getTurns().size(),
                            title.isBlank());
                    throw invalidResult();
                }
                suggestions
                        .addObject()
                        .put("title", title)
                        .put("startSequenceNo", sources.getTurns().get(first - 1).getSequence())
                        .put("endSequenceNo", sources.getTurns().get(last - 1).getSequence());
                next = last + 1;
            }
            if (next != sources.getTurns().size() + 1) {
                log.warn(
                        "Incomplete CHAPTER_TOPIC_DETECTION partition: next={} expectedEnd={}",
                        next,
                        sources.getTurns().size() + 1);
                throw invalidResult();
            }
            data.set("suggestions", suggestions);
        } else {
            var summary = parsed.path("summary");
            if (!summary.isTextual() || summary.asText().isBlank()) throw invalidResult();
            data.put("draft", summary.asText());
            if (job.getTask() == GenerationTask.CHAPTER_SUMMARY_GENERATION) {
                UUID id =
                        chapters.createDraft(
                                job.getProjectId(),
                                conversation,
                                sources.getStage(),
                                job.getTargetId(),
                                sources.getRevision(),
                                summary.asText());
                data.put("summaryId", id.toString());
            }
        }
        jobs.storeSteps(job, sources.getStage(), steps.toString());
        jobs.finish(job, data, job.getTask().isCondense() ? "REVIEW_REQUIRED" : "COMPLETED");
    }

    private static ApiProblem invalidResult() {
        return new ApiProblem(
                ErrorCode.PROVIDER_UNAVAILABLE, "Generation result did not match its schema.");
    }

    private static String error(JsonNode result) {
        if (!result.has("error_category"))
            return result.path("dispatched").asBoolean()
                    ? null
                    : ErrorCode.PROVIDER_UNAVAILABLE.name();
        return switch (result.path("error_category").asText()) {
            case "CONFIGURATION_BLOCKED" -> ErrorCode.PLATFORM_CREDENTIAL_UNAVAILABLE.name();
            case "RATE_LIMIT_RETRYABLE" -> ErrorCode.PROVIDER_RATE_LIMITED.name();
            case "HARD_QUOTA_BLOCKED" -> ErrorCode.PROVIDER_QUOTA_EXHAUSTED.name();
            default -> ErrorCode.PROVIDER_UNAVAILABLE.name();
        };
    }
}
