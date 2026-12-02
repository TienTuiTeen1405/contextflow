package com.contextflow.sot.service.impl;

import com.contextflow.context.dto.SourceOfTruthRecordDto;
import com.contextflow.context.dto.SourceOfTruthRequest;
import com.contextflow.context.dto.SourceOfTruthResult;
import com.contextflow.context.port.SourceOfTruthPort;
import com.contextflow.sot.dto.SotDecisionResponse;
import com.contextflow.sot.entity.SotDecision;
import com.contextflow.sot.entity.SotDecisionEvidence;
import com.contextflow.sot.repository.SotDecisionEvidenceRepository;
import com.contextflow.sot.repository.SotDecisionRepository;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SotRetrievalService implements SourceOfTruthPort {
    private static final List<String> CURRENT_STATUSES = List.of("ACTIVE");
    private static final List<String> HISTORICAL_STATUSES = List.of("ACTIVE", "SUPERSEDED");

    private final SotDecisionRepository decisions;
    private final SotDecisionEvidenceRepository evidences;

    @Override
    @Transactional(readOnly = true)
    public SourceOfTruthResult retrieve(SourceOfTruthRequest request) {
        if (request == null || request.getProjectId() == null) {
            return SourceOfTruthResult.empty();
        }
        List<String> statuses =
                "HISTORICAL_OR_COMPARE".equals(request.getTimeScope())
                        ? HISTORICAL_STATUSES
                        : CURRENT_STATUSES;
        List<SotDecision> rows =
                decisions.findByProjectIdAndStatusInOrderByConfirmedAtDesc(
                        request.getProjectId(), statuses);
        if (rows.isEmpty()) {
            return SourceOfTruthResult.empty();
        }
        List<UUID> ids = rows.stream().map(SotDecision::getId).toList();
        Map<UUID, List<SotDecisionEvidence>> byDecision = new LinkedHashMap<>();
        for (SotDecisionEvidence ev :
                evidences.findByProjectIdAndDecisionIdInOrderByCreatedAtAsc(
                        request.getProjectId(), ids)) {
            byDecision.computeIfAbsent(ev.getDecisionId(), ignored -> new ArrayList<>()).add(ev);
        }
        List<SourceOfTruthRecordDto> records =
                rows.stream()
                        .map(d ->
                                SourceOfTruthRecordDto.builder()
                                        .decisionId(d.getId())
                                        .title(d.getTitle())
                                        .scopeDescription(d.getScopeDescription())
                                        .decisionContent(d.getDecisionContent())
                                        .rationale(d.getRationale())
                                        .status(d.getStatus())
                                        .supersedesDecisionId(d.getSupersedesDecisionId())
                                        .sourceRevision(String.valueOf(d.getSourceRevision()))
                                        .confirmedAt(d.getConfirmedAt())
                                        .linkStatus(
                                                SotDecisionResponse.resolveEvidenceStatus(
                                                        byDecision.get(d.getId())))
                                        .build())
                        .toList();
        return SourceOfTruthResult.builder().records(records).build();
    }
}
