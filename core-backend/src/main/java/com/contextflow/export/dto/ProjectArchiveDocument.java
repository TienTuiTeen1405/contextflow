package com.contextflow.export.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** PROJECT_ARCHIVE export: Knowledge Base and Source of Truth stay in separate collections. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProjectArchiveDocument implements ExportDocument {
    private String exportVersion;
    private Instant exportedAt;
    private ProjectExport project;

    @JsonProperty("project_knowledge_base")
    private List<KnowledgeItemExport> knowledgeBase;

    @JsonProperty("source_of_truth")
    private List<SotDecisionExport> sourceOfTruth;
}
