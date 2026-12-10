package com.contextflow.export.service.impl;

import com.contextflow.common.api.ApiProblem;
import com.contextflow.common.api.ErrorCode;
import com.contextflow.common.idempotency.OperationReceiptRecord;
import com.contextflow.common.idempotency.OperationReceiptService;
import com.contextflow.export.config.ExportProperties;
import com.contextflow.export.dto.ExportCreateRequest;
import com.contextflow.export.dto.ExportDownload;
import com.contextflow.export.dto.ExportJobResponse;
import com.contextflow.export.dto.ExportScope;
import com.contextflow.export.dto.ExportStatus;
import com.contextflow.export.entity.ExportJob;
import com.contextflow.export.mapper.ExportJobMapper;
import com.contextflow.export.renderer.ExportRenderer;
import com.contextflow.export.repository.ExportJobRepository;
import com.contextflow.export.repository.ExportReadRepository;
import com.contextflow.export.service.ExportDocumentAssembler;
import com.contextflow.export.service.ExportService;
import com.contextflow.export.storage.ExportFileStorage;
import com.contextflow.identity.service.CurrentUserProvider;
import com.contextflow.project.service.ProjectService;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Slf4j
@Service
@RequiredArgsConstructor
public class ExportServiceImpl implements ExportService {
    private static final String SCOPE_CREATE = "EXPORT_CREATE";
    private static final String RECEIPT_EXPORT_ID = "exportId";
    private static final Duration RECEIPT_TTL = Duration.ofHours(24);

    private final CurrentUserProvider currentUserProvider;
    private final ProjectService projects;
    private final OperationReceiptService receipts;
    private final ExportJobRepository jobs;
    private final ExportReadRepository readRepository;
    private final ExportDocumentAssembler assembler;
    private final ExportRenderer renderer;
    private final ExportFileStorage storage;
    private final ExportJobMapper mapper;
    private final ExportProperties properties;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;

    @Override
    public ExportJobResponse create(String idempotencyKey, ExportCreateRequest request) {
        UUID userId = currentUserProvider.getCurrentUserId();
        String key = receipts.requireValidKey(idempotencyKey);
        requireMatchingTarget(request);
        byte[] payloadHash = receipts.canonicalHash(request);

        Optional<OperationReceiptRecord> replay =
                receipts.findReplay(userId, SCOPE_CREATE, key, payloadHash);
        if (replay.isPresent()) {
            return replayJob(exportId(replay.get()));
        }

        ExportJob job = newJob(userId, request);
        UUID registeredId = register(job, key, payloadHash);
        if (registeredId.equals(job.getId())) {
            generate(job);
            return get(registeredId);
        }
        return replayJob(registeredId);
    }

    @Override
    public ExportJobResponse get(UUID exportId) {
        ExportJob job = requireOwnedJob(exportId);
        return mapper.toResponse(job, currentStatus(job), fileName(job));
    }

    @Override
    @Transactional(readOnly = true)
    public ExportDownload download(UUID exportId) {
        ExportJob job = requireOwnedJob(exportId);
        ExportStatus status = currentStatus(job);
        if (status == ExportStatus.EXPIRED || status == ExportStatus.PURGED) {
            throw fileGone();
        }
        if (status != ExportStatus.COMPLETED) {
            throw new ApiProblem(
                    ErrorCode.CONFLICT_STALE_REVISION, "Export file is not ready for download.");
        }
        if (job.getConversationId() != null
                && readRepository
                        .findConversation(job.getProjectId(), job.getConversationId())
                        .isEmpty()) {
            throw new ApiProblem(
                    ErrorCode.SOURCE_DELETED, "The exported conversation was deleted.");
        }
        Resource file =
                storage.find(job.getStorageObjectKey()).orElseThrow(ExportServiceImpl::fileGone);
        return new ExportDownload(file, fileName(job), job.getExportFormat());
    }

    private static void requireMatchingTarget(ExportCreateRequest request) {
        boolean needsProject = request.getExportScope() != ExportScope.PERSONAL_INTELLIGENCE;
        boolean needsConversation = request.getExportScope() == ExportScope.CONVERSATION;
        if (needsProject != (request.getProjectId() != null)
                || needsConversation != (request.getConversationId() != null)) {
            throw ApiProblem.invalid("projectId and conversationId must match exportScope.");
        }
    }

    private ExportJob newJob(UUID userId, ExportCreateRequest request) {
        UUID id = UUID.randomUUID();
        return ExportJob.builder()
                .id(id)
                .userId(userId)
                .projectId(request.getProjectId())
                .conversationId(request.getConversationId())
                .exportScope(request.getExportScope())
                .exportFormat(request.getExportFormat())
                .status(ExportStatus.PROCESSING)
                .storageObjectKey(ExportFileStorage.keyFor(id, request.getExportFormat()))
                .createdAt(now())
                .build();
    }

    /**
     * Stores the job together with its idempotency receipt. When a concurrent request already owns
     * the key, this job is rolled back and the other job's ID is returned.
     */
    private UUID register(ExportJob job, String key, byte[] payloadHash) {
        return transactionTemplate.execute(status -> {
            if (job.getProjectId() != null) {
                projects.requireAccessibleForUpdate(job.getProjectId());
            }
            if (job.getConversationId() != null) {
                readRepository
                        .findConversation(job.getProjectId(), job.getConversationId())
                        .orElseThrow(ApiProblem::missing);
            }
            jobs.saveAndFlush(job);
            UUID registeredId =
                    exportId(
                            receipts.recordReceipt(
                                    job.getUserId(),
                                    job.getProjectId(),
                                    SCOPE_CREATE,
                                    key,
                                    payloadHash,
                                    201,
                                    Map.of(RECEIPT_EXPORT_ID, job.getId()),
                                    RECEIPT_TTL));
            if (!registeredId.equals(job.getId())) {
                status.setRollbackOnly();
            }
            return registeredId;
        });
    }

    /** Reads, renders and stores the file outside the registering transaction. */
    private void generate(ExportJob job) {
        try {
            byte[] content =
                    renderer.render(
                            assembler.assemble(
                                    job.getExportScope(),
                                    job.getProjectId(),
                                    job.getConversationId()),
                            job.getExportFormat());
            storage.write(job.getStorageObjectKey(), content);
            publish(job, content.length);
        } catch (ApiProblem problem) {
            discard(job);
            throw problem;
        } catch (RuntimeException ex) {
            log.warn(
                    "Export generation failed exportId={} exc_type={}",
                    job.getId(),
                    ex.getClass().getSimpleName());
            discard(job);
        }
    }

    /** A Project that started deleting meanwhile must not get a newly published file. */
    private void publish(ExportJob job, long fileSizeBytes) {
        Boolean published =
                transactionTemplate.execute(status -> {
                    if (job.getProjectId() != null) {
                        projects.requireAccessibleForUpdate(job.getProjectId());
                    }
                    Instant completedAt = now();
                    return jobs.complete(
                                    job.getId(),
                                    fileSizeBytes,
                                    completedAt,
                                    completedAt.plus(properties.getFileTtl()))
                            > 0;
                });
        if (!Boolean.TRUE.equals(published)) {
            storage.delete(job.getStorageObjectKey());
        }
    }

    private ExportJobResponse replayJob(UUID exportId) {
        ExportJob job = requireOwnedJob(exportId);
        if (job.getStatus() == ExportStatus.FAILED
                && job.getConversationId() != null
                && readRepository
                        .findConversation(job.getProjectId(), job.getConversationId())
                        .isEmpty()) {
            throw ApiProblem.missing();
        }
        return mapper.toResponse(job, currentStatus(job), fileName(job));
    }

    private void discard(ExportJob job) {
        storage.delete(job.getStorageObjectKey());
        jobs.closeWithoutFile(job.getId(), ExportStatus.FAILED);
    }

    private ExportJob requireOwnedJob(UUID exportId) {
        ExportJob job =
                jobs.findByIdAndUserId(exportId, currentUserProvider.getCurrentUserId())
                        .orElseThrow(ApiProblem::missing);
        if (job.getProjectId() != null) {
            projects.requireAccessible(job.getProjectId());
        }
        return job;
    }

    /** A finished file counts as expired at its deadline, even before cleanup removes it. */
    private ExportStatus currentStatus(ExportJob job) {
        return job.getStatus() == ExportStatus.COMPLETED
                        && !clock.instant().isBefore(job.getExpiresAt())
                ? ExportStatus.EXPIRED
                : job.getStatus();
    }

    private static String fileName(ExportJob job) {
        String scope = job.getExportScope().name().toLowerCase(Locale.ROOT).replace('_', '-');
        return "contextflow-"
                + scope
                + "-"
                + ExportFileStorage.keyFor(job.getId(), job.getExportFormat());
    }

    private static UUID exportId(OperationReceiptRecord receipt) {
        return UUID.fromString(receipt.getResultRef().get(RECEIPT_EXPORT_ID).asText());
    }

    private static ApiProblem fileGone() {
        return new ApiProblem(ErrorCode.RESOURCE_NOT_FOUND, "Export file is no longer available.");
    }

    /** PostgreSQL keeps microseconds; truncating keeps responses equal to the stored values. */
    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }
}
