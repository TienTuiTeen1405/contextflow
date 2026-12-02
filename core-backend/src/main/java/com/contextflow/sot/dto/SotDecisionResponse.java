package com.contextflow.sot.dto;

import com.contextflow.sot.entity.SotDecision;
import com.contextflow.sot.entity.SotDecisionEvidence;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record SotDecisionResponse(
        UUID id,
        UUID projectId,
        String title,
        String scopeDescription,
        String decisionContent,
        String rationale,
        String status,
        UUID supersedesDecisionId,
        UUID confirmedByUserId,
        Instant confirmedAt,
        long sourceRevision,
        String evidenceStatus,
        List<SotDecisionEvidenceResponse> evidences,
        Instant createdAt,
        Instant updatedAt) {

    public static SotDecisionResponse from(
            SotDecision decision, List<SotDecisionEvidence> evidences) {
        List<SotDecisionEvidenceResponse> evidenceViews =
                evidences.stream().map(SotDecisionEvidenceResponse::from).toList();
        return new SotDecisionResponse(
                decision.getId(),
                decision.getProjectId(),
                decision.getTitle(),
                decision.getScopeDescription(),
                decision.getDecisionContent(),
                decision.getRationale(),
                decision.getStatus(),
                decision.getSupersedesDecisionId(),
                decision.getConfirmedByUserId(),
                decision.getConfirmedAt(),
                decision.getSourceRevision(),
                resolveEvidenceStatus(evidences),
                evidenceViews,
                decision.getCreatedAt(),
                decision.getUpdatedAt());
    }

    public static String resolveEvidenceStatus(List<SotDecisionEvidence> evidences) {
        if (evidences == null || evidences.isEmpty()) {
            return "UNAVAILABLE";
        }
        return evidences.stream().anyMatch(e -> "AVAILABLE".equals(e.getEvidenceStatus()))
                ? "AVAILABLE"
                : "UNAVAILABLE";
    }
}
