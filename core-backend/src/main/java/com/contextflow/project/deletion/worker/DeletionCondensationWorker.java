package com.contextflow.project.deletion.worker;

import com.contextflow.ai.client.GenerateAiClient;
import com.contextflow.ai.repository.GenerateSourceTurn;
import com.contextflow.ai.repository.GenerationJob;
import com.contextflow.ai.usage.GenerationCallAccounting;
import com.contextflow.common.api.ApiProblem;
import com.contextflow.common.api.ErrorCode;
import com.contextflow.common.idempotency.OperationReceiptService;
import com.contextflow.credential.entity.AiCredential;
import com.contextflow.credential.service.DecryptedCredentialSnapshot;
import com.contextflow.credential.service.PlatformJobCredential;
import com.contextflow.identity.UserIdentity;
import com.contextflow.project.deletion.dto.DeletionSessionStatus;
import com.contextflow.project.deletion.dto.DeletionStageStatus;
import com.contextflow.project.deletion.repository.DeletionJobRepository;
import com.contextflow.project.deletion.repository.DeletionScopeRepository;
import com.contextflow.project.deletion.repository.DeletionSessionRepository;
import com.contextflow.project.deletion.repository.DeletionSessionRepository.DeletionSessionRecord;
import com.contextflow.project.deletion.repository.DeletionSessionRepository.DeletionStageItemRecord;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@RequiredArgsConstructor
public class DeletionCondensationWorker implements DeletionCondensationRunner {
    private static final String TASK_TYPE = "MAIN_STAGE_CONDENSATION";

    private final DeletionJobRepository jobRepository;
    private final DeletionSessionRepository sessionRepository;
    private final DeletionScopeRepository scopeRepository;
    private final PlatformJobCredential credentials;
    private final GenerateAiClient aiClient;
    private final GenerationCallAccounting usage;
    private final OperationReceiptService hashing;
    private final TransactionTemplate transactions;
    private final ObjectMapper json;

    @Override
    public boolean runNext() {
        Optional<GenerationJob> claimed =
                transactions.execute(tx -> jobRepository.claimNextCondensationJob());
        if (claimed == null || claimed.isEmpty()) {
            return false;
        }
        GenerationJob job = claimed.get();
        SecurityContext previous = SecurityContextHolder.getContext();
        SecurityContext actor = SecurityContextHolder.createEmptyContext();
        actor.setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        (UserIdentity) job::getUserId, null, List.of()));
        SecurityContextHolder.setContext(actor);
        try {
            process(job);
        } catch (ApiProblem ex) {
            failSafely(job, ex.code().name());
        } catch (RuntimeException ex) {
            failSafely(job, ErrorCode.PROVIDER_UNAVAILABLE.name());
        } finally {
            SecurityContextHolder.setContext(previous);
        }
        return true;
    }

    private void process(GenerationJob job) {
        UUID projectId = job.getProjectId();
        UUID stageId = job.getTargetId();
        ObjectNode payload = job.getPayload();
        UUID sessionId = UUID.fromString(payload.path("sessionId").asText());
        UUID credentialId = UUID.fromString(payload.path("credentialId").asText());
        long credentialVersion = payload.path("credentialVersion").asLong();

        List<GenerateSourceTurn> turns =
                transactions.execute(tx -> loadValidatedTurns(job, sessionId, stageId));
        if (turns == null) {
            return;
        }
        DecryptedCredentialSnapshot key =
                credentials.resolve(job.getUserId(), credentialId, credentialVersion);

        UUID callId = UUID.randomUUID();
        Instant start = Instant.now();
        JsonNode response = aiClient.generate(job, callId, key.getApiKey(), turns);
        String failure = mapError(response);
        if (failure != null) {
            transactions.executeWithoutResult(tx -> {
                usage.finish(job, callId, key, start, response, failure);
                failJobAndStage(job, sessionId, stageId, failure);
            });
            return;
        }

        JsonNode summary = response.path("parsed_json").path("summary");
        JsonNode steps = response.path("native_output_steps");
        if (!summary.isTextual() || summary.asText().isBlank() || !steps.isArray()) {
            String invalidCode = ErrorCode.PROVIDER_UNAVAILABLE.name();
            transactions.executeWithoutResult(tx -> {
                usage.finish(job, callId, key, start, response, invalidCode);
                failJobAndStage(job, sessionId, stageId, invalidCode);
            });
            return;
        }

        try {
            transactions.executeWithoutResult(tx ->
                    completeIfStillActive(
                            job,
                            sessionId,
                            stageId,
                            key,
                            callId,
                            start,
                            response,
                            summary.asText(),
                            steps));
        } catch (RuntimeException ex) {
            String code =
                    ex instanceof ApiProblem p
                            ? p.code().name()
                            : ErrorCode.PROVIDER_UNAVAILABLE.name();
            transactions.executeWithoutResult(
                    tx -> usage.finish(job, callId, key, start, response, code));
            throw ex;
        }
    }

    private List<GenerateSourceTurn> loadValidatedTurns(
            GenerationJob job, UUID sessionId, UUID stageId) {
        UUID projectId = job.getProjectId();
        GenerationJob locked = jobRepository.findJob(projectId, job.getId(), true).orElse(null);
        DeletionSessionRecord session =
                sessionRepository.findSession(projectId, sessionId, true).orElse(null);
        DeletionStageItemRecord item =
                sessionRepository.findStageItem(projectId, sessionId, stageId, true).orElse(null);
        if (locked == null
                || session == null
                || item == null
                || !"PROCESSING".equals(locked.getStatus())
                || !job.getWorkerToken().equals(locked.getWorkerToken())
                || session.getStatus() != DeletionSessionStatus.PREPARING
                || item.getStageStatus() != DeletionStageStatus.PROCESSING
                || !job.getId().equals(item.getCondensationJobId())) {
            return null;
        }
        List<GenerateSourceTurn> turns = scopeRepository.loadMainStageTurns(projectId, stageId);
        byte[] currentHash = hashing.canonicalHash(List.of(TASK_TYPE, stageId, turns));
        if (job.getFingerprint() != null
                && !MessageDigest.isEqual(job.getFingerprint(), currentHash)) {
            throw new ApiProblem(
                    ErrorCode.CONFLICT_STALE_REVISION, "Main stage source turns changed.");
        }
        return turns;
    }

    private void completeIfStillActive(
            GenerationJob job,
            UUID sessionId,
            UUID stageId,
            DecryptedCredentialSnapshot key,
            UUID callId,
            Instant start,
            JsonNode response,
            String summaryText,
            JsonNode steps) {
        UUID projectId = job.getProjectId();
        GenerationJob locked = jobRepository.findJob(projectId, job.getId(), true).orElse(null);
        DeletionSessionRecord session =
                sessionRepository.findSession(projectId, sessionId, true).orElse(null);
        DeletionStageItemRecord item =
                sessionRepository.findStageItem(projectId, sessionId, stageId, true).orElse(null);
        if (locked == null
                || session == null
                || item == null
                || !"PROCESSING".equals(locked.getStatus())
                || !job.getWorkerToken().equals(locked.getWorkerToken())
                || session.getStatus() != DeletionSessionStatus.PREPARING
                || item.getStageStatus() != DeletionStageStatus.PROCESSING
                || !job.getId().equals(item.getCondensationJobId())) {
            usage.finish(job, callId, key, start, response, null);
            jobRepository.cancelNonTerminalJob(projectId, job.getId());
            return;
        }

        AiCredential active = credentials.preflight(job.getUserId());
        if (!key.getCredentialId().equals(active.getId())
                || active.getCredentialVersion() != key.getCredentialVersion()) {
            throw new ApiProblem(
                    ErrorCode.PLATFORM_CREDENTIAL_UNAVAILABLE, "Platform credential changed.");
        }

        jobRepository.storeProviderSteps(projectId, job.getId(), stageId, steps.toString());

        ObjectNode updatedPayload = locked.getPayload().deepCopy();
        String stageTitle = updatedPayload.path("stageTitle").asText("").trim();
        String noteTitle =
                stageTitle.isEmpty() ? "Condensed stage note" : stageTitle + " — Condensed Note";
        ArrayNode drafts = json.createArrayNode();
        drafts.addObject().put("title", noteTitle).put("content", summaryText);
        updatedPayload.set("draftUnits", drafts);

        jobRepository.finishJob(projectId, job.getId(), updatedPayload, "REVIEW_REQUIRED", null);
        sessionRepository.updateStageItem(
                projectId,
                sessionId,
                stageId,
                DeletionStageStatus.REVIEW_REQUIRED,
                job.getId(),
                item.isSkipWarningAcknowledged());
        usage.finish(job, callId, key, start, response, null);
    }

    private void failSafely(GenerationJob job, String errorCode) {
        UUID sessionId = UUID.fromString(job.getPayload().path("sessionId").asText());
        transactions.executeWithoutResult(
                tx -> failJobAndStage(job, sessionId, job.getTargetId(), errorCode));
    }

    private void failJobAndStage(
            GenerationJob job, UUID sessionId, UUID stageId, String errorCode) {
        UUID projectId = job.getProjectId();
        jobRepository.finishJob(projectId, job.getId(), null, "FAILED", errorCode);
        sessionRepository
                .findStageItem(projectId, sessionId, stageId, true)
                .filter(item ->
                        item.getStageStatus() == DeletionStageStatus.PROCESSING
                                && job.getId().equals(item.getCondensationJobId()))
                .ifPresent(item ->
                        sessionRepository.updateStageItem(
                                projectId,
                                sessionId,
                                stageId,
                                DeletionStageStatus.FAILED,
                                job.getId(),
                                item.isSkipWarningAcknowledged()));
    }

    private static String mapError(JsonNode result) {
        if (!result.has("error_category")) {
            return result.path("dispatched").asBoolean()
                    ? null
                    : ErrorCode.PROVIDER_UNAVAILABLE.name();
        }
        return switch (result.path("error_category").asText()) {
            case "CONFIGURATION_BLOCKED" -> ErrorCode.PLATFORM_CREDENTIAL_UNAVAILABLE.name();
            case "RATE_LIMIT_RETRYABLE" -> ErrorCode.PROVIDER_RATE_LIMITED.name();
            case "HARD_QUOTA_BLOCKED" -> ErrorCode.PROVIDER_QUOTA_EXHAUSTED.name();
            default -> ErrorCode.PROVIDER_UNAVAILABLE.name();
        };
    }
}
