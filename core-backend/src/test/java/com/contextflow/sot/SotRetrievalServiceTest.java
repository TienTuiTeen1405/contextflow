package com.contextflow.sot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.contextflow.context.dto.SourceOfTruthRequest;
import com.contextflow.context.dto.SourceOfTruthResult;
import com.contextflow.sot.entity.SotDecision;
import com.contextflow.sot.entity.SotDecisionEvidence;
import com.contextflow.sot.repository.SotDecisionEvidenceRepository;
import com.contextflow.sot.repository.SotDecisionRepository;
import com.contextflow.sot.service.impl.SotRetrievalService;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SotRetrievalServiceTest {
    private final SotDecisionRepository decisions = mock(SotDecisionRepository.class);
    private final SotDecisionEvidenceRepository evidences =
            mock(SotDecisionEvidenceRepository.class);
    private final SotRetrievalService service = new SotRetrievalService(decisions, evidences);

    @Test
    void currentScopeQueriesOnlyActiveAndPreservesEvidenceStatus() {
        UUID projectId = UUID.randomUUID();
        UUID dId = UUID.randomUUID();
        SotDecision active = decision(dId, projectId, "ACTIVE");
        SotDecisionEvidence unavailable = new SotDecisionEvidence();
        unavailable.setDecisionId(dId);
        unavailable.setEvidenceStatus("UNAVAILABLE");

        when(decisions.findByProjectIdAndStatusInOrderByConfirmedAtDesc(
                        projectId, List.of("ACTIVE")))
                .thenReturn(List.of(active));
        when(evidences.findByProjectIdAndDecisionIdInOrderByCreatedAtAsc(eq(projectId), any()))
                .thenReturn(List.of(unavailable));

        SourceOfTruthResult result =
                service.retrieve(
                        SourceOfTruthRequest.builder()
                                .projectId(projectId)
                                .timeScope("CURRENT")
                                .build());

        assertFalse(result.isDegraded());
        assertEquals(1, result.getRecords().size());
        assertEquals("UNAVAILABLE", result.getRecords().get(0).getLinkStatus());
        verify(decisions)
                .findByProjectIdAndStatusInOrderByConfirmedAtDesc(projectId, List.of("ACTIVE"));
    }

    @Test
    void historicalScopeQueriesActiveAndSupersededExcludingRevoked() {
        UUID projectId = UUID.randomUUID();
        when(decisions.findByProjectIdAndStatusInOrderByConfirmedAtDesc(
                        projectId, List.of("ACTIVE", "SUPERSEDED")))
                .thenReturn(List.of());

        SourceOfTruthResult result =
                service.retrieve(
                        SourceOfTruthRequest.builder()
                                .projectId(projectId)
                                .timeScope("HISTORICAL_OR_COMPARE")
                                .build());

        assertFalse(result.isDegraded());
        assertEquals(0, result.getRecords().size());
        verify(decisions)
                .findByProjectIdAndStatusInOrderByConfirmedAtDesc(
                        projectId, List.of("ACTIVE", "SUPERSEDED"));
    }

    private static SotDecision decision(UUID id, UUID projectId, String status) {
        SotDecision d = new SotDecision();
        d.setId(id);
        d.setProjectId(projectId);
        d.setTitle("Title");
        d.setScopeDescription("Scope");
        d.setDecisionContent("Content");
        d.setStatus(status);
        d.setSourceRevision(1L);
        d.setConfirmedAt(Instant.now());
        return d;
    }
}
