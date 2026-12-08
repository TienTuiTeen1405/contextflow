package com.contextflow.admin.encryption.service;

import com.contextflow.admin.encryption.dto.KekRotationJobResponse;
import java.util.UUID;

public interface KekRotationService {
    KekRotationJobResponse enqueueRotation(UUID correlationId);

    KekRotationJobResponse getJob(UUID jobId);
}
