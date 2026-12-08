package com.contextflow.admin.jobs.service;

import com.contextflow.admin.jobs.dto.AdminAiJobsPageResponse;
import com.contextflow.admin.jobs.dto.AdminEmbeddingOutboxPageResponse;
import com.contextflow.admin.jobs.dto.AdminEmbeddingOutboxResumeRequest;
import com.contextflow.admin.jobs.dto.AdminEmbeddingOutboxResumeResponse;
import java.util.UUID;

public interface AdminMonitoringService {
    AdminAiJobsPageResponse listAiJobs(
            int page, int size, String status, String jobType, UUID projectId);

    AdminEmbeddingOutboxPageResponse listEmbeddingOutbox(
            int page, int size, String status, UUID projectId);

    AdminEmbeddingOutboxResumeResponse resumeBlockedOutbox(
            AdminEmbeddingOutboxResumeRequest request);
}
