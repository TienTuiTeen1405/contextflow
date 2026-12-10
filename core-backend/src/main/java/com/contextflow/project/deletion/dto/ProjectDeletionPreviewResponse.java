package com.contextflow.project.deletion.dto;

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
public class ProjectDeletionPreviewResponse {
    private UUID projectId;
    private String projectName;
    private long conversationCount;
    private long mainStageCount;
    private long subBranchCount;
    private long turnCount;
    private long activeKnowledgeItemCount;
    private long sotDecisionCount;
    private long exportJobCount;
}
