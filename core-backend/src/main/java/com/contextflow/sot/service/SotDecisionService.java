package com.contextflow.sot.service;

import com.contextflow.sot.dto.SotDecisionCreateRequest;
import com.contextflow.sot.dto.SotDecisionListResponse;
import com.contextflow.sot.dto.SotDecisionResponse;
import java.util.UUID;

public interface SotDecisionService {
    SotDecisionListResponse list(UUID projectId, boolean includeHistorical);

    SotDecisionResponse create(
            UUID projectId, String idempotencyKey, SotDecisionCreateRequest request);

    SotDecisionResponse supersede(
            UUID projectId,
            UUID decisionId,
            String idempotencyKey,
            SotDecisionCreateRequest request);

    SotDecisionResponse revoke(UUID projectId, UUID decisionId, String idempotencyKey);
}
