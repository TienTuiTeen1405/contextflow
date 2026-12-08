package com.contextflow.project.deletion.service;

import com.contextflow.project.deletion.dto.DeletionSessionResponse;
import java.util.UUID;

public interface DeletionExecutionService {
    DeletionSessionResponse executeSession(UUID projectId, UUID sessionId, String idempotencyKey);
}
