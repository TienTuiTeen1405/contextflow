package com.contextflow.export.dto;

import java.time.Instant;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** CONVERSATION export in Main Stage, Chapter, Turn and Sub-Branch order. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConversationDocument implements ExportDocument {
    private String exportVersion;
    private Instant exportedAt;
    private ProjectExport project;
    private ConversationExport conversation;
    private List<StageExport> stages;
}
