package com.contextflow.export.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Main Stage with its chapters, main Turns and Sub-Branches. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StageExport {
    private UUID id;
    private UUID parentStageId;
    private int stageOrder;
    private String title;
    private String status;
    private Instant createdAt;
    private List<ChapterExport> chapters;
    private List<TurnExport> turns;
    private List<SubBranchExport> subBranches;
}
