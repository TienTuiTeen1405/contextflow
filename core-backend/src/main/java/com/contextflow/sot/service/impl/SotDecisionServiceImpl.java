package com.contextflow.sot.service.impl;

import com.contextflow.common.api.ApiProblem;
import com.contextflow.common.api.ErrorCode;
import com.contextflow.common.idempotency.OperationReceiptRecord;
import com.contextflow.common.idempotency.OperationReceiptService;
import com.contextflow.identity.service.CurrentUserProvider;
import com.contextflow.project.service.ProjectService;
import com.contextflow.sot.dto.SotDecisionCreateRequest;
import com.contextflow.sot.dto.SotDecisionListResponse;
import com.contextflow.sot.dto.SotDecisionResponse;
import com.contextflow.sot.dto.SotEvidenceInput;
import com.contextflow.sot.entity.SotDecision;
import com.contextflow.sot.entity.SotDecisionEvidence;
import com.contextflow.sot.repository.SotDecisionEvidenceRepository;
import com.contextflow.sot.repository.SotDecisionRepository;
import com.contextflow.sot.service.SotDecisionService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@RequiredArgsConstructor
public class SotDecisionServiceImpl implements SotDecisionService {
    private static final String SCOPE_CREATE = "SOT_CREATE";
    private static final String SCOPE_SUPERSEDE = "SOT_SUPERSEDE";
    private static final String SCOPE_REVOKE = "SOT_REVOKE";
    private static final Duration RECEIPT_TTL = Duration.ofHours(24);
    private static final Set<String> ALLOWED_EVIDENCE_KINDS =
            Set.of("KB_ITEM", "MAIN_TURN", "SUB_BRANCH_TURN");

    private final SotDecisionRepository decisions;
    private final SotDecisionEvidenceRepository evidences;
    private final ProjectService projects;
    private final CurrentUserProvider currentUserProvider;
    private final OperationReceiptService receiptService;
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public SotDecisionListResponse list(UUID projectId, boolean includeHistorical) {
        projects.requireAccessible(projectId);
        List<SotDecision> rows =
                includeHistorical
                        ? decisions.findByProjectIdOrderByConfirmedAtDesc(projectId)
                        : decisions.findByProjectIdAndStatusOrderByConfirmedAtDesc(
                                projectId, "ACTIVE");
        if (rows.isEmpty()) {
            return new SotDecisionListResponse(List.of());
        }
        List<UUID> ids = rows.stream().map(SotDecision::getId).toList();
        Map<UUID, List<SotDecisionEvidence>> byDecision = new LinkedHashMap<>();
        for (SotDecisionEvidence ev :
                evidences.findByProjectIdAndDecisionIdInOrderByCreatedAtAsc(projectId, ids)) {
            byDecision.computeIfAbsent(ev.getDecisionId(), ignored -> new ArrayList<>()).add(ev);
        }
        List<SotDecisionResponse> items =
                rows.stream()
                        .map(d ->
                                SotDecisionResponse.from(
                                        d, byDecision.getOrDefault(d.getId(), List.of())))
                        .toList();
        return new SotDecisionListResponse(items);
    }

    @Override
    public SotDecisionResponse create(
            UUID projectId, String idempotencyKey, SotDecisionCreateRequest request) {
        UUID userId = currentUserProvider.getCurrentUserId();
        String validKey = receiptService.requireValidKey(idempotencyKey);
        byte[] payloadHash =
                receiptService.canonicalHash(Map.of("projectId", projectId, "request", request));

        Optional<OperationReceiptRecord> replay =
                receiptService.findReplay(userId, SCOPE_CREATE, validKey, payloadHash);
        if (replay.isPresent()) {
            projects.requireAccessible(projectId);
            return deserializeResponse(replay.get());
        }

        return transactionTemplate.execute(status -> {
            projects.requireAccessibleForUpdate(projectId);
            validateConfirmedAndEvidences(projectId, request);
            Instant now = clock.instant();
            SotDecisionResponse response =
                    createActiveDecision(projectId, userId, null, request, now);
            receiptService.recordReceipt(
                    userId,
                    projectId,
                    SCOPE_CREATE,
                    validKey,
                    payloadHash,
                    201,
                    response,
                    RECEIPT_TTL);
            return response;
        });
    }

    @Override
    public SotDecisionResponse supersede(
            UUID projectId,
            UUID decisionId,
            String idempotencyKey,
            SotDecisionCreateRequest request) {
        UUID userId = currentUserProvider.getCurrentUserId();
        String validKey = receiptService.requireValidKey(idempotencyKey);
        byte[] payloadHash =
                receiptService.canonicalHash(
                        Map.of(
                                "projectId",
                                projectId,
                                "decisionId",
                                decisionId,
                                "request",
                                request));

        Optional<OperationReceiptRecord> replay =
                receiptService.findReplay(userId, SCOPE_SUPERSEDE, validKey, payloadHash);
        if (replay.isPresent()) {
            projects.requireAccessible(projectId);
            return deserializeResponse(replay.get());
        }

        return transactionTemplate.execute(status -> {
            projects.requireAccessibleForUpdate(projectId);
            validateConfirmedAndEvidences(projectId, request);
            SotDecision target =
                    decisions
                            .findForUpdateByIdAndProjectId(decisionId, projectId)
                            .orElseThrow(ApiProblem::missing);
            if (!"ACTIVE".equals(target.getStatus())) {
                throw new ApiProblem(
                        ErrorCode.CONFLICT_STALE_REVISION,
                        "Only ACTIVE decisions can be superseded.");
            }
            if (decisions.existsByProjectIdAndSupersedesDecisionId(projectId, decisionId)) {
                throw new ApiProblem(
                        ErrorCode.CONFLICT_STALE_REVISION, "Decision already has a successor.");
            }

            Instant now = clock.instant();
            target.setStatus("SUPERSEDED");
            target.setUpdatedAt(now);
            decisions.saveAndFlush(target);

            SotDecisionResponse response =
                    createActiveDecision(projectId, userId, decisionId, request, now);
            receiptService.recordReceipt(
                    userId,
                    projectId,
                    SCOPE_SUPERSEDE,
                    validKey,
                    payloadHash,
                    201,
                    response,
                    RECEIPT_TTL);
            return response;
        });
    }

    @Override
    public SotDecisionResponse revoke(UUID projectId, UUID decisionId, String idempotencyKey) {
        UUID userId = currentUserProvider.getCurrentUserId();
        String validKey = receiptService.requireValidKey(idempotencyKey);
        byte[] payloadHash =
                receiptService.canonicalHash(
                        Map.of("projectId", projectId, "decisionId", decisionId));

        Optional<OperationReceiptRecord> replay =
                receiptService.findReplay(userId, SCOPE_REVOKE, validKey, payloadHash);
        if (replay.isPresent()) {
            projects.requireAccessible(projectId);
            return deserializeResponse(replay.get());
        }

        return transactionTemplate.execute(status -> {
            projects.requireAccessibleForUpdate(projectId);
            SotDecision target =
                    decisions
                            .findForUpdateByIdAndProjectId(decisionId, projectId)
                            .orElseThrow(ApiProblem::missing);
            if (!"ACTIVE".equals(target.getStatus())) {
                throw new ApiProblem(
                        ErrorCode.CONFLICT_STALE_REVISION, "Only ACTIVE decisions can be revoked.");
            }
            Instant now = clock.instant();
            target.setStatus("REVOKED");
            target.setUpdatedAt(now);
            decisions.saveAndFlush(target);

            List<SotDecisionEvidence> evs =
                    evidences.findByProjectIdAndDecisionIdOrderByCreatedAtAsc(
                            projectId, decisionId);
            SotDecisionResponse response = SotDecisionResponse.from(target, evs);
            receiptService.recordReceipt(
                    userId,
                    projectId,
                    SCOPE_REVOKE,
                    validKey,
                    payloadHash,
                    200,
                    response,
                    RECEIPT_TTL);
            return response;
        });
    }

    private SotDecisionResponse createActiveDecision(
            UUID projectId,
            UUID userId,
            UUID supersedesDecisionId,
            SotDecisionCreateRequest request,
            Instant now) {
        SotDecision decision = new SotDecision();
        decision.setId(UUID.randomUUID());
        decision.setProjectId(projectId);
        decision.setTitle(request.getTitle().trim());
        decision.setScopeDescription(request.getScopeDescription().trim());
        decision.setDecisionContent(request.getDecisionContent().trim());
        decision.setRationale(request.getRationale().trim());
        decision.setStatus("ACTIVE");
        decision.setSupersedesDecisionId(supersedesDecisionId);
        decision.setConfirmedByUserId(userId);
        decision.setConfirmedAt(now);
        decision.setSourceRevision(1L);
        decision.setCreatedAt(now);
        decision.setUpdatedAt(now);
        decisions.saveAndFlush(decision);

        List<SotDecisionEvidence> savedEvidences =
                saveEvidences(projectId, decision.getId(), request.getEvidences(), now);
        return SotDecisionResponse.from(decision, savedEvidences);
    }

    private void validateConfirmedAndEvidences(UUID projectId, SotDecisionCreateRequest request) {
        if (!Boolean.TRUE.equals(request.getUserConfirmed())) {
            throw ApiProblem.invalid("userConfirmed must be true.");
        }
        for (SotEvidenceInput item : request.getEvidences()) {
            String kind = item.getEvidenceKind();
            if (kind == null || !ALLOWED_EVIDENCE_KINDS.contains(kind)) {
                throw ApiProblem.invalid("Unsupported evidenceKind: " + kind);
            }
            if (!evidenceExistsInProject(projectId, kind, item.getEvidenceSourceId())) {
                throw ApiProblem.invalid(
                        "Evidence source not found in project: "
                                + kind
                                + ":"
                                + item.getEvidenceSourceId());
            }
        }
    }

    private boolean evidenceExistsInProject(UUID projectId, String kind, UUID sourceId) {
        Integer count =
                switch (kind) {
                    case "KB_ITEM" ->
                            jdbc.queryForObject(
                                    "SELECT count(*) FROM contextflow.knowledge_items WHERE id = ? AND project_id = ? AND is_active = true",
                                    Integer.class,
                                    sourceId,
                                    projectId);
                    case "MAIN_TURN" ->
                            jdbc.queryForObject(
                                    "SELECT count(*) FROM contextflow.turns WHERE id = ? AND project_id = ? AND sub_branch_id IS NULL",
                                    Integer.class,
                                    sourceId,
                                    projectId);
                    case "SUB_BRANCH_TURN" ->
                            jdbc.queryForObject(
                                    "SELECT count(*) FROM contextflow.turns WHERE id = ? AND project_id = ? AND sub_branch_id IS NOT NULL",
                                    Integer.class,
                                    sourceId,
                                    projectId);
                    default -> 0;
                };
        return count != null && count > 0;
    }

    private List<SotDecisionEvidence> saveEvidences(
            UUID projectId, UUID decisionId, List<SotEvidenceInput> inputs, Instant now) {
        List<SotDecisionEvidence> saved = new ArrayList<>(inputs.size());
        for (SotEvidenceInput input : inputs) {
            SotDecisionEvidence entity = new SotDecisionEvidence();
            entity.setId(UUID.randomUUID());
            entity.setProjectId(projectId);
            entity.setDecisionId(decisionId);
            entity.setEvidenceKind(input.getEvidenceKind());
            entity.setEvidenceSourceId(input.getEvidenceSourceId());
            entity.setDisplayLabel(input.getDisplayLabel());
            entity.setEvidenceStatus("AVAILABLE");
            entity.setCreatedAt(now);
            saved.add(entity);
        }
        return evidences.saveAll(saved);
    }

    private SotDecisionResponse deserializeResponse(OperationReceiptRecord record) {
        try {
            return objectMapper.treeToValue(record.getResultRef(), SotDecisionResponse.class);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Unable to deserialize SoT receipt payload.", ex);
        }
    }
}
