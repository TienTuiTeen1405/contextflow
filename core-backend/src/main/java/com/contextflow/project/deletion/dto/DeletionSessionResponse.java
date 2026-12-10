package com.contextflow.project.deletion.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeletionSessionResponse {
    private UUID sessionId;
    private UUID projectId;
    private DeletionTargetType targetType;
    private UUID targetId;
    private DeletionSessionStatus status;
    private boolean canExecute;
    private Instant createdAt;
    private Instant updatedAt;
    private Instant finishedAt;
    private List<DeletionStageItemResponse> stages;
}
