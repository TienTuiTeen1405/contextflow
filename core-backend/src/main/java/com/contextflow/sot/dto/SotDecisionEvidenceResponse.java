package com.contextflow.sot.dto;

import com.contextflow.sot.entity.SotDecisionEvidence;
import java.time.Instant;
import java.util.UUID;

public record SotDecisionEvidenceResponse(
        UUID id,
        String evidenceKind,
        UUID evidenceSourceId,
        String displayLabel,
        String evidenceStatus,
        UUID tombstoneId,
        Instant createdAt) {

    public static SotDecisionEvidenceResponse from(SotDecisionEvidence evidence) {
        return new SotDecisionEvidenceResponse(
                evidence.getId(),
                evidence.getEvidenceKind(),
                evidence.getEvidenceSourceId(),
                evidence.getDisplayLabel(),
                evidence.getEvidenceStatus(),
                evidence.getTombstoneId(),
                evidence.getCreatedAt());
    }
}
