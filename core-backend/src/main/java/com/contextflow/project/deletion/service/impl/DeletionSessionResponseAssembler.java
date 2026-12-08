package com.contextflow.project.deletion.service.impl;

import com.contextflow.project.deletion.dto.DeletionDraftUnit;
import com.contextflow.project.deletion.dto.DeletionSessionResponse;
import com.contextflow.project.deletion.dto.DeletionSessionStatus;
import com.contextflow.project.deletion.dto.DeletionStageItemResponse;
import com.contextflow.project.deletion.dto.DeletionStageStatus;
import com.contextflow.project.deletion.repository.DeletionJobRepository;
import com.contextflow.project.deletion.repository.DeletionJobRepository.JobPayloadRow;
import com.contextflow.project.deletion.repository.DeletionSessionRepository.DeletionSessionRecord;
import com.contextflow.project.deletion.repository.DeletionSessionRepository.DeletionStageItemRecord;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DeletionSessionResponseAssembler {
    private final DeletionJobRepository jobRepository;

    public DeletionSessionResponse toResponse(
            DeletionSessionRecord session, List<DeletionStageItemRecord> items) {
        List<UUID> jobIds =
                items.stream()
                        .map(DeletionStageItemRecord::getCondensationJobId)
                        .filter(Objects::nonNull)
                        .toList();
        Map<UUID, JobPayloadRow> payloads =
                jobRepository.findPayloadsByIds(session.getProjectId(), jobIds);

        List<DeletionStageItemResponse> stages =
                items.stream()
                        .map(item ->
                                toStageResponse(item, payloads.get(item.getCondensationJobId())))
                        .sorted(Comparator.comparingInt(DeletionStageItemResponse::getStageOrder))
                        .toList();

        return DeletionSessionResponse.builder()
                .sessionId(session.getId())
                .projectId(session.getProjectId())
                .targetType(session.getTargetType())
                .targetId(session.getTargetId())
                .status(session.getStatus())
                .canExecute(session.getStatus() == DeletionSessionStatus.READY_FOR_CONFIRM)
                .createdAt(session.getCreatedAt())
                .updatedAt(session.getUpdatedAt())
                .finishedAt(session.getFinishedAt())
                .stages(stages)
                .build();
    }

    private DeletionStageItemResponse toStageResponse(
            DeletionStageItemRecord item, JobPayloadRow jobRow) {
        JsonNode payload = jobRow != null ? jobRow.getPayload() : null;
        String title =
                item.getStageTitle() != null
                        ? item.getStageTitle()
                        : (payload != null
                                ? payload.path("stageTitle").asText("Deleted stage")
                                : "Deleted stage");
        int order =
                item.getStageOrder() > 0
                        ? item.getStageOrder()
                        : (payload != null ? payload.path("stageOrder").asInt(0) : 0);

        List<DeletionDraftUnit> drafts = new ArrayList<>();
        if (payload != null && payload.path("draftUnits").isArray()) {
            for (JsonNode unit : payload.path("draftUnits")) {
                drafts.add(
                        DeletionDraftUnit.builder()
                                .title(unit.path("title").asText(""))
                                .content(unit.path("content").asText(""))
                                .build());
            }
        }

        List<UUID> savedIds = new ArrayList<>();
        if (payload != null && payload.path("savedKnowledgeItemIds").isArray()) {
            for (JsonNode idNode : payload.path("savedKnowledgeItemIds")) {
                if (idNode.isTextual() && !idNode.asText().isBlank()) {
                    savedIds.add(UUID.fromString(idNode.asText()));
                }
            }
        }

        String errorCode =
                item.getStageStatus() == DeletionStageStatus.FAILED && jobRow != null
                        ? jobRow.getErrorCode()
                        : null;

        return DeletionStageItemResponse.builder()
                .stageId(item.getMainStageId())
                .stageTitle(title)
                .stageOrder(order)
                .stageStatus(item.getStageStatus())
                .condensationJobId(item.getCondensationJobId())
                .errorCode(errorCode)
                .skipWarningAcknowledged(item.isSkipWarningAcknowledged())
                .draftUnits(drafts)
                .savedKnowledgeItemIds(savedIds)
                .build();
    }
}
