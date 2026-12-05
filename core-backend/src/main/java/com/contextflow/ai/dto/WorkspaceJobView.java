package com.contextflow.ai.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.UUID;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class WorkspaceJobView {
    private UUID jobId;
    private String taskType;
    private String status;
    private List<UUID> turnIds;
    private String draft;
    private JsonNode suggestions;
    private UUID summaryId;
    private UUID knowledgeItemId;
    private String errorCode;
}
