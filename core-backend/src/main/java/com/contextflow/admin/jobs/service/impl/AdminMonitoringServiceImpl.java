package com.contextflow.admin.jobs.service.impl;

import com.contextflow.admin.jobs.dto.AdminAiJobsPageResponse;
import com.contextflow.admin.jobs.dto.AdminEmbeddingOutboxPageResponse;
import com.contextflow.admin.jobs.dto.AdminEmbeddingOutboxResumeRequest;
import com.contextflow.admin.jobs.dto.AdminEmbeddingOutboxResumeResponse;
import com.contextflow.admin.jobs.repository.AdminMonitoringRepository;
import com.contextflow.admin.jobs.service.AdminMonitoringService;
import com.contextflow.admin.security.AdminAccessGuard;
import com.contextflow.common.api.ApiProblem;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminMonitoringServiceImpl implements AdminMonitoringService {

    private static final Set<String> VALID_AI_JOB_STATUSES =
            Set.of("PENDING", "PROCESSING", "REVIEW_REQUIRED", "COMPLETED", "FAILED", "CANCELLED");

    private static final Set<String> VALID_AI_JOB_TYPES =
            Set.of(
                    "MAIN_STAGE_CONDENSATION",
                    "CONVERSATION_CONDENSATION",
                    "SUB_BRANCH_CHERRY_PICK_CONDENSE",
                    "SUB_BRANCH_CONDENSE_ALL",
                    "CHAPTER_TOPIC_DETECTION",
                    "CHAPTER_SUMMARY_GENERATION",
                    "INDEX_GENERATION_REBUILD",
                    "PROJECT_DELETION_CLEANUP",
                    "CREDENTIAL_KEK_ROTATION");

    private static final Set<String> VALID_OUTBOX_STATUSES =
            Set.of(
                    "PENDING",
                    "IN_PROGRESS",
                    "COMPLETED",
                    "CONFIGURATION_BLOCKED",
                    "HARD_QUOTA_BLOCKED",
                    "FAILED",
                    "CANCELLED");

    private static final List<String> DEFAULT_RESUMABLE_STATUSES =
            List.of("CONFIGURATION_BLOCKED", "HARD_QUOTA_BLOCKED");

    private static final Set<String> RESUMABLE_STATUSES =
            Set.of("CONFIGURATION_BLOCKED", "HARD_QUOTA_BLOCKED");

    private final AdminAccessGuard adminAccessGuard;
    private final AdminMonitoringRepository repository;

    @Override
    @Transactional(readOnly = true)
    public AdminAiJobsPageResponse listAiJobs(
            int page, int size, String status, String jobType, UUID projectId) {
        adminAccessGuard.requireAdmin();

        String normalizedStatus = normalizeFilter(status, VALID_AI_JOB_STATUSES, "job status");
        String normalizedJobType = normalizeFilter(jobType, VALID_AI_JOB_TYPES, "jobType");
        return repository.listAiJobs(page, size, normalizedStatus, normalizedJobType, projectId);
    }

    @Override
    @Transactional(readOnly = true)
    public AdminEmbeddingOutboxPageResponse listEmbeddingOutbox(
            int page, int size, String status, UUID projectId) {
        adminAccessGuard.requireAdmin();

        String normalizedStatus = normalizeFilter(status, VALID_OUTBOX_STATUSES, "outbox status");
        return repository.listEmbeddingOutbox(page, size, normalizedStatus, projectId);
    }

    @Override
    @Transactional
    public AdminEmbeddingOutboxResumeResponse resumeBlockedOutbox(
            AdminEmbeddingOutboxResumeRequest request) {
        adminAccessGuard.requireAdmin();

        UUID projectId = request == null ? null : request.getProjectId();
        List<String> requestedStatuses = request == null ? null : request.getStatuses();

        List<String> targetStatuses;
        if (requestedStatuses == null || requestedStatuses.isEmpty()) {
            targetStatuses = DEFAULT_RESUMABLE_STATUSES;
        } else {
            targetStatuses =
                    requestedStatuses.stream()
                            .map(val ->
                                    normalizeFilter(val, RESUMABLE_STATUSES, "resumable status"))
                            .distinct()
                            .toList();
            if (targetStatuses.stream().anyMatch(val -> val == null)) {
                throw ApiProblem.invalid("Resumable status must not be blank.");
            }
        }

        int resumedCount = repository.resumeBlockedOutbox(projectId, targetStatuses);
        return AdminEmbeddingOutboxResumeResponse.builder()
                .resumedCount(resumedCount)
                .statuses(targetStatuses)
                .projectId(projectId)
                .build();
    }

    private static String normalizeFilter(String raw, Set<String> allowed, String label) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String normalized = raw.trim().toUpperCase();
        if (!allowed.contains(normalized)) {
            throw ApiProblem.invalid("Invalid " + label + " filter.");
        }
        return normalized;
    }
}
