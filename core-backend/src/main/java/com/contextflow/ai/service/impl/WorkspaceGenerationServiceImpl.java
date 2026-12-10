package com.contextflow.ai.service.impl;

import com.contextflow.ai.dto.*;
import com.contextflow.ai.repository.*;
import com.contextflow.ai.service.*;
import com.contextflow.common.api.*;
import com.contextflow.common.idempotency.*;
import com.contextflow.conversation.service.ConversationScope;
import com.contextflow.credential.service.PlatformJobCredential;
import com.contextflow.identity.service.CurrentUserProvider;
import com.contextflow.knowledge.dto.KnowledgeItemType;
import com.contextflow.knowledge.service.BranchKnowledgeService;
import com.contextflow.sot.service.SotAutoDistillationService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class WorkspaceGenerationServiceImpl implements WorkspaceGenerationService {
    private final GenerationJobRepository jobs;
    private final GenerationSourceService sources;
    private final ConversationScope scope;
    private final CurrentUserProvider identity;
    private final ContinuityEpochService models;
    private final WorkspaceOperation operations;
    private final PlatformJobCredential credentials;
    private final BranchKnowledgeService knowledge;
    private final SotAutoDistillationService sotAutoDistillationService;
    private final ObjectMapper json;

    @Override
    @Transactional
    public JobAcceptedResponse start(
            UUID project,
            UUID conversation,
            UUID stage,
            UUID target,
            GenerationTask task,
            CondenseRequest selection,
            String key) {
        scope.requireConversation(project, conversation, true);
        return operations.execute(
                project,
                task.name(),
                key,
                Arrays.asList(project, conversation, stage, target, selection),
                202,
                JobAcceptedResponse.class,
                () -> {
                    List<UUID> chosen = selection == null ? null : selection.getTurnIds();
                    if (task == GenerationTask.SUB_BRANCH_CHERRY_PICK_CONDENSE
                            && (chosen == null
                                    || chosen.isEmpty()
                                    || new HashSet<>(chosen).size() != chosen.size()))
                        throw ApiProblem.invalid("CHERRY_PICK requires distinct turnIds.");
                    if (task == GenerationTask.SUB_BRANCH_CONDENSE_ALL
                            && chosen != null
                            && !chosen.isEmpty()) throw ApiProblem.invalid("ALL takes no turnIds.");
                    var snapshot =
                            sources.snapshot(
                                    project,
                                    conversation,
                                    stage,
                                    target,
                                    task,
                                    task == GenerationTask.SUB_BRANCH_CHERRY_PICK_CONDENSE
                                            ? chosen
                                            : null,
                                    null);
                    UUID user = identity.getCurrentUserId();
                    var credential = credentials.preflight(user);
                    var config = models.resolveChatModelConfig(task.name());
                    if (!"PLATFORM".equals(config.getCredentialOwnerScope())
                            || !"INTERACTIONS".equals(config.getApiInterface())) {
                        throw new ApiProblem(
                                ErrorCode.PROVIDER_UNAVAILABLE,
                                "The generation task is not configured for Platform Interactions.");
                    }
                    ObjectNode payload =
                            json.createObjectNode()
                                    .put("stageId", snapshot.getStage().toString())
                                    .put("conversationId", conversation.toString())
                                    .put("chapterRevision", snapshot.getRevision())
                                    .put("model", config.getPrimaryModel())
                                    .put("apiInterface", config.getApiInterface())
                                    .put("provider", config.getProvider())
                                    .put("credentialId", credential.getId().toString())
                                    .put("credentialVersion", credential.getCredentialVersion());
                    payload.set(
                            "turnIds",
                            json.valueToTree(
                                    snapshot.getTurns().stream()
                                            .map(GenerateSourceTurn::getId)
                                            .toList()));
                    UUID job = UUID.randomUUID();
                    jobs.insert(
                            job, project, user, target, task, payload, snapshot.getFingerprint());
                    return new JobAcceptedResponse(job);
                });
    }

    @Override
    @Transactional(readOnly = true)
    public WorkspaceJobView get(UUID project, UUID conversation, UUID branch, UUID jobId) {
        scope.requireConversation(project, conversation, false);
        GenerationJob job = loadScoped(project, conversation, branch, jobId, false);
        var data = job.getPayload();
        return WorkspaceJobView.builder()
                .jobId(jobId)
                .taskType(job.getTask().name())
                .status(job.getStatus())
                .errorCode(job.getErrorCode())
                .turnIds(ids(data))
                .draft(data.path("draft").asText(null))
                .suggestions(data.get("suggestions"))
                .summaryId(optionalId(data, "summaryId"))
                .knowledgeItemId(optionalId(data, "knowledgeItemId"))
                .build();
    }

    private GenerationJob loadScoped(
            UUID project, UUID conversation, UUID branch, UUID jobId, boolean write) {
        if (branch != null) scope.branch(project, conversation, branch, write);
        var job = jobs.find(project, jobId, write);
        if (!identity.getCurrentUserId().equals(job.getUserId())
                || (branch != null
                        && (!job.getTask().isCondense() || !branch.equals(job.getTargetId()))))
            throw ApiProblem.missing();
        if (branch != null && job.getPayload().isEmpty() && write)
            throw GenerationSourceService.stale();
        if (!conversation.toString().equals(job.getPayload().path("conversationId").asText()))
            throw ApiProblem.missing();
        if (branch == null && job.getTask().isCondense())
            scope.branch(project, conversation, job.getTargetId(), false);
        return job;
    }

    @Override
    @Transactional
    public KnowledgeConfirmationResponse confirm(
            UUID project,
            UUID conversation,
            UUID branch,
            UUID jobId,
            NoteConfirmationRequest request) {
        scope.requireConversation(project, conversation, true);
        var job = loadScoped(project, conversation, branch, jobId, true);
        ObjectNode data = job.getPayload();
        String content =
                request == null || request.getContent() == null
                        ? data.path("draft").asText("")
                        : request.getContent();
        if ("COMPLETED".equals(job.getStatus())) {
            if (!OperationReceiptService.sha256HexLfNormalized(content)
                    .equals(data.path("confirmedHash").asText()))
                throw GenerationSourceService.stale();
            return new KnowledgeConfirmationResponse(optionalId(data, "knowledgeItemId"));
        }
        if (!"REVIEW_REQUIRED".equals(job.getStatus())) throw GenerationSourceService.stale();
        if (content.isBlank()) throw ApiProblem.invalid("Confirmed content cannot be blank.");
        UUID stage = UUID.fromString(data.path("stageId").asText());
        sources.snapshot(
                project,
                conversation,
                stage,
                branch,
                job.getTask(),
                job.getTask() == GenerationTask.SUB_BRANCH_CHERRY_PICK_CONDENSE ? ids(data) : null,
                job.getFingerprint());
        UUID item =
                knowledge.save(
                        project,
                        conversation,
                        stage,
                        branch,
                        null,
                        KnowledgeItemType.CONDENSED_CONTEXT_NOTE,
                        "Condensed Context Note",
                        content);
        data.put("knowledgeItemId", item.toString())
                .put("confirmedHash", OperationReceiptService.sha256HexLfNormalized(content));
        jobs.finish(job, data, "COMPLETED");
        sotAutoDistillationService.distillConfirmedKnowledgeAsync(
                identity.getCurrentUserId(), project, item, "Condensed Context Note", content);
        return new KnowledgeConfirmationResponse(item);
    }

    private List<UUID> ids(ObjectNode data) {
        return json.convertValue(data.get("turnIds"), new TypeReference<List<UUID>>() {});
    }

    private static UUID optionalId(ObjectNode data, String key) {
        return data.hasNonNull(key) ? UUID.fromString(data.path(key).asText()) : null;
    }
}
